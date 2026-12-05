package br.dev.erick.scamradar.ai;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.testing.FamilySessions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The guardian's AI switch (T6.5). The tests have no token: the AI is never called here. */
@IntegrationTest
@AutoConfigureMockMvc
class AiSettingsTest {

    @Autowired
    MockMvc mvc;

    private FamilySessions family;
    private MockHttpSession guardian;

    @BeforeEach
    void setUp() throws Exception {
        family = new FamilySessions(mvc);
        guardian = family.guardian();
    }

    @AfterEach
    void turnTheAiBackOn() throws Exception {
        set(guardian, "{\"enabled\":true}");
    }

    @Test
    void theGuardianSeesWhetherThereIsATokenButNeverTheToken() throws Exception {
        mvc.perform(get("/api/admin/ai").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.usedToday").value(0))
                .andExpect(jsonPath("$.dailyLimit").isNumber())
                .andExpect(jsonPath("$.model").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.apiKey").doesNotExist());
    }

    @Test
    void theGuardianTurnsTheAiOffForTheWholeFamily() throws Exception {
        set(guardian, "{\"enabled\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(get("/api/admin/ai").session(guardian))
                .andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void anEmptyBodyNeverTurnsItOff() throws Exception {
        set(guardian, "{}").andExpect(status().isBadRequest());

        mvc.perform(get("/api/admin/ai").session(guardian))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void onlyAGuardianSeesOrTouchesTheSwitch() throws Exception {
        MockHttpSession mom = family.protectedMember(guardian, "Mãe da IA", "mae-ia");

        mvc.perform(get("/api/admin/ai").session(mom)).andExpect(status().isForbidden());
        set(mom, "{\"enabled\":false}").andExpect(status().isForbidden());
    }

    private ResultActions set(MockHttpSession session, String body) throws Exception {
        return mvc.perform(put("/api/admin/ai")
                .with(xsrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
