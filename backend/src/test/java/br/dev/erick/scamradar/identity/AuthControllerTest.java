package br.dev.erick.scamradar.identity;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class AuthControllerTest {

    private static final String SETUP = """
            {"name": "Erick", "username": "erick", "email": "guardiao@example.com",
             "password": "senha-forte-1", "confirmation": "senha-forte-1"}
            """;

    @Autowired
    MockMvc mvc;

    @Test
    void asksForSetupWhenNobodyExists() throws Exception {
        mvc.perform(get("/api/auth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setupRequired").value(true))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void setupCreatesTheGuardianAndSignsIn() throws Exception {
        var session = setUpGuardian();

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Erick"))
                .andExpect(jsonPath("$.role").value("GUARDIAN"))
                .andExpect(jsonPath("$.notifyByEmail").value(true));
    }

    @Test
    void setupHappensOnlyOnce() throws Exception {
        setUpGuardian();

        mvc.perform(post("/api/auth/setup")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SETUP))
                .andExpect(status().isConflict());
    }

    @Test
    void setupRejectsDifferentPasswords() throws Exception {
        mvc.perform(post("/api/auth/setup")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SETUP.replace("\"confirmation\": \"senha-forte-1\"", "\"confirmation\": \"outra\"")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("As senhas não conferem."));
    }

    @Test
    void logsInWithTheRightPassword() throws Exception {
        setUpGuardian();

        mvc.perform(login("ERICK", "senha-forte-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("erick"))
                .andExpect(cookie().exists("DS_REMEMBER"));
    }

    @Test
    void rejectsAWrongPassword() throws Exception {
        setUpGuardian();

        mvc.perform(login("erick", "errada"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuário ou senha inválidos."));
    }

    @Test
    void locksAfterFiveFailures() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(login("visitante", "errada")).andExpect(status().isUnauthorized());
        }

        mvc.perform(login("visitante", "errada")).andExpect(status().isTooManyRequests());
    }

    @Test
    void refusesPostsWithoutCsrfToken() throws Exception {
        mvc.perform(post("/api/auth/setup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SETUP))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectsTheApi() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        var session = setUpGuardian();

        mvc.perform(post("/api/auth/logout").with(xsrf()).session(session)).andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    private MockHttpSession setUpGuardian() throws Exception {
        var result = mvc.perform(post("/api/auth/setup")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SETUP))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("GUARDIAN"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession();
    }

    private static org.springframework.test.web.servlet.RequestBuilder login(String username, String password) {
        return post("/api/auth/login")
                .with(xsrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}");
    }
}
