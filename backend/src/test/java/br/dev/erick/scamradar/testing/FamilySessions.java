package br.dev.erick.scamradar.testing;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Signs the family in through the real API, the way the front does: setup, invite link, accept. */
public final class FamilySessions {

    public static final String PASSWORD = "senha-forte-1";

    private final MockMvc mvc;

    public FamilySessions(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** The first access: Erick becomes the guardian. */
    public MockHttpSession guardian() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/setup")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Erick", "username": "erick", "email": "guardiao@example.com",
                                 "password": "%s", "confirmation": "%s"}
                                """.formatted(PASSWORD, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        return session(result);
    }

    /** The token of a new invite link. */
    public String invite(MockHttpSession guardian, String name, String role) throws Exception {
        MvcResult result = mvc.perform(post("/api/admin/invites")
                        .with(xsrf())
                        .session(guardian)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\", \"role\": \"" + role + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    public MockHttpSession accept(String token, String username) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/invites/" + token)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "%s", "password": "%s", "confirmation": "%s"}
                                """.formatted(username, PASSWORD, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        return session(result);
    }

    /** Invited by the guardian and already signed in. */
    public MockHttpSession protectedMember(MockHttpSession guardian, String name, String username) throws Exception {
        return accept(invite(guardian, name, "PROTECTED"), username);
    }

    private static MockHttpSession session(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession();
    }
}
