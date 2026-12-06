package br.dev.erick.scamradar.analysis.service;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.DetectorRunStatus;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.testing.FamilySessions;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** The per-detector metrics at /api/actuator (T8.4, RNF08): guardians only; health stays open to anyone. */
@IntegrationTest
@AutoConfigureMockMvc
class AnalysisMetricsTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    AnalysisMetrics metrics;

    @Test
    void guardiansReadHowEachDetectorWent() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession guardian = family.guardian();
        MockHttpSession mom = family.protectedMember(guardian, "Mãe", "mae");
        metrics.detectorRun(
                new DetectorResult("METRICS_TEST", DetectorRunStatus.TIMEOUT, 4000, Detection.nothing()),
                Duration.ofSeconds(4));

        mvc.perform(get("/api/actuator/metrics/scamradar.detector.run")
                        .param("tag", "detector:METRICS_TEST")
                        .session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[?(@.statistic == 'COUNT')].value")
                        .value(contains(1.0)))
                .andExpect(jsonPath("$.measurements[?(@.statistic == 'MAX')].value")
                        .value(contains(4.0)))
                .andExpect(jsonPath("$.availableTags[*].tag").value(hasItems("status", "found")));
        mvc.perform(get("/api/actuator/metrics").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").value(hasItems("scamradar.detector.run")));

        mvc.perform(get("/api/actuator/metrics").session(mom)).andExpect(status().isForbidden());
        mvc.perform(get("/api/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsOpenAndUpWithoutAnEmailServer() throws Exception {
        mvc.perform(get("/api/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
