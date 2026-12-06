package br.dev.erick.scamradar.analysis.service;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.model.DetectorSettings;
import br.dev.erick.scamradar.testing.FamilySessions;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Detectors on and off, and their weights (T8.2): what the guardian sees and what the next analysis uses. */
@IntegrationTest
@AutoConfigureMockMvc
class DetectorSettingsTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    DetectorRunner runner;

    @Autowired
    DetectorSettingsService settings;

    @Autowired
    Clock clock;

    private FamilySessions family;
    private MockHttpSession guardian;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM analysis");
        family = new FamilySessions(mvc);
        guardian = family.guardian();
    }

    @Test
    void everyDetectorHasANameAndAGroupAndTheAiIsLeftToItsSwitch() {
        assertThat(DetectorSettingsService.catalogIds()).containsExactlyInAnyOrderElementsOf(runner.configurableIds());
        assertThat(runner.detectorIds()).contains("AI_CONTEXT");
        assertThat(DetectorSettingsService.catalogIds()).doesNotContain("AI_CONTEXT");
    }

    @Test
    void allOnWithWeightOneUntilTheGuardianChangesSomething() throws Exception {
        mvc.perform(get("/api/admin/detectors").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(runner.configurableIds().size()))
                .andExpect(jsonPath("$[0].id").value("MSG_CODE_REQUEST"))
                .andExpect(jsonPath("$[0].title").value("Pede o código que chegou por SMS"))
                .andExpect(jsonPath("$[0].group").value("MESSAGE"))
                .andExpect(jsonPath("$[0].enabled").value(true))
                .andExpect(jsonPath("$[0].weight").value(1.0))
                .andExpect(jsonPath("$[0].fired").value(0))
                .andExpect(jsonPath("$[?(@.id == 'AI_CONTEXT')]").isEmpty());

        assertThat(settings.current()).isEqualTo(DetectorSettings.DEFAULTS);
    }

    @Test
    void countsTheAnalysesOfTheLast90DaysWhereADetectorFoundSomething() throws Exception {
        Instant now = clock.instant();
        UUID recent = analysis(now.minus(Duration.ofDays(3)));
        signal(recent, "MSG_URGENCY");
        signal(recent, "MSG_URGENCY");
        signal(analysis(now.minus(Duration.ofDays(30))), "MSG_URGENCY");
        signal(analysis(now.minus(Duration.ofDays(100))), "MSG_URGENCY");

        mvc.perform(get("/api/admin/detectors").session(guardian))
                .andExpect(jsonPath("$[?(@.id == 'MSG_URGENCY')].fired").value(2));
    }

    @Test
    void theGuardianSwitchesOffOneAndLightensAnother() throws Exception {
        set(guardian, "MSG_URGENCY", "{\"enabled\":false,\"weight\":1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("MSG_URGENCY"))
                .andExpect(jsonPath("$.title").value("Pressa ou ameaça"))
                .andExpect(jsonPath("$.enabled").value(false));
        set(guardian, "BOLETO_CHECK_DIGIT", "{\"enabled\":true,\"weight\":0.5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").value(0.5));
        // changing it again updates the same line
        set(guardian, "BOLETO_CHECK_DIGIT", "{\"enabled\":true,\"weight\":0.75}")
                .andExpect(status().isOk());

        DetectorSettings current = settings.current();
        assertThat(current.enabled("MSG_URGENCY")).isFalse();
        assertThat(current.enabled("BOLETO_CHECK_DIGIT")).isTrue();
        assertThat(current.weight("BOLETO_CHECK_DIGIT")).isEqualTo(0.75);
        assertThat(current.weight("MSG_CODE_REQUEST")).isEqualTo(1.0);
        mvc.perform(get("/api/admin/detectors").session(guardian))
                .andExpect(jsonPath("$[?(@.id == 'MSG_URGENCY')].enabled").value(false))
                .andExpect(jsonPath("$[?(@.id == 'BOLETO_CHECK_DIGIT')].weight").value(0.75));
    }

    @Test
    void refusesTheAiUnknownDetectorsAndWeightsOutOfRange() throws Exception {
        set(guardian, "AI_CONTEXT", "{\"enabled\":false,\"weight\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Não encontramos o detector."));
        set(guardian, "NOPE", "{\"enabled\":false,\"weight\":1}").andExpect(status().isNotFound());
        set(guardian, "MSG_URGENCY", "{\"enabled\":true,\"weight\":3}").andExpect(status().isBadRequest());
        set(guardian, "MSG_URGENCY", "{\"enabled\":true,\"weight\":0.1}").andExpect(status().isBadRequest());
        set(guardian, "MSG_URGENCY", "{\"weight\":1}").andExpect(status().isBadRequest());

        assertThat(settings.current()).isEqualTo(DetectorSettings.DEFAULTS);
    }

    @Test
    void onlyAGuardianSeesOrTouchesTheDetectors() throws Exception {
        MockHttpSession mom = family.protectedMember(guardian, "Mãe dos detectores", "mae-detectores");

        mvc.perform(get("/api/admin/detectors").session(mom)).andExpect(status().isForbidden());
        set(mom, "MSG_URGENCY", "{\"enabled\":false,\"weight\":1}").andExpect(status().isForbidden());
    }

    private ResultActions set(MockHttpSession session, String id, String body) throws Exception {
        return mvc.perform(put("/api/admin/detectors/" + id)
                .with(xsrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID analysis(Instant at) {
        UUID id = UUID.randomUUID();
        long guardianId = jdbc.queryForObject("SELECT max(id) FROM app_user WHERE role = 'GUARDIAN'", Long.class);
        jdbc.update(
                """
                INSERT INTO analysis (id, user_id, owner_name, source, status, content_sha256, score, verdict,
                                      scam_type, created_at, completed_at, purge_at)
                VALUES (?, ?, 'Erick', 'PASTE', 'DONE', ?, 30, 'SUSPICIOUS', 'GENERIC', ?, ?, ?)""",
                id,
                guardianId,
                "0".repeat(64),
                Timestamp.from(at),
                Timestamp.from(at),
                Timestamp.from(at.plus(Duration.ofDays(90))));
        return id;
    }

    private void signal(UUID analysis, String code) {
        jdbc.update("""
                INSERT INTO analysis_signal (analysis_id, detector_id, code, severity, confidence, title, why, scam_type)
                VALUES (?, ?, ?, 'MEDIUM', 0.8, 'Pressa ou ameaça', 'Teste dos detectores', 'GENERIC')""", analysis, code, code);
    }
}
