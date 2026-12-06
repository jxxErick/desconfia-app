package br.dev.erick.scamradar.family;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.testing.FamilySessions;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** The guardian's dashboard (T8.1, RF41), over analyses written straight to the database at chosen moments. */
@IntegrationTest
@AutoConfigureMockMvc
class DashboardTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

    MockHttpSession guardian;
    MockHttpSession mom;
    long guardianId;
    long momId;
    ZoneId zone;
    YearMonth current;
    YearMonth first;

    @BeforeEach
    void family() throws Exception {
        // a clean slate inside this test's transaction, which rolls back
        jdbc.update("DELETE FROM analysis");
        var family = new FamilySessions(mvc);
        guardian = family.guardian();
        mom = family.protectedMember(guardian, "Mãe", "mae");
        guardianId = jdbc.queryForObject("SELECT max(id) FROM app_user WHERE role = 'GUARDIAN'", Long.class);
        momId = jdbc.queryForObject("SELECT id FROM app_user WHERE username = 'mae'", Long.class);
        zone = clock.getZone();
        current = YearMonth.now(clock);
        first = current.minusMonths(5);
    }

    @Test
    void theGuardianSeesEachMonthTheScamTypesTheBrandsAndTheScamsAvoided() throws Exception {
        Instant now = clock.instant();
        Instant lastMonth = middleOf(current.minusMonths(1));
        UUID relative = analysis(now, "LIKELY_SCAM", "FAKE_RELATIVE");
        UUID phishing = analysis(now, "SUSPICIOUS", "PHISHING");
        UUID delivery = analysis(lastMonth, "LIKELY_SCAM", "PHISHING");
        UUID harmless = analysis(now, "NO_SIGNS", "GENERIC");
        signal(relative, "MSG_BRAND_MENTION", "Itaú");
        signal(phishing, "MSG_BRAND_MENTION", "Itaú");
        signal(phishing, "LINK_LOOKALIKE", "Itaú"); // the same analysis counts once
        signal(delivery, "LINK_LOOKALIKE", "Correios");
        signal(harmless, "MSG_BRAND_MENTION", "Nubank"); // named by a harmless message: not imitated
        answered(relative, "SCAM", now);
        answered(delivery, "SCAM", lastMonth);
        answered(phishing, "CALL_ME", now); // not a scam avoided

        mvc.perform(get("/api/dashboard").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.months.length()").value(6))
                .andExpect(jsonPath("$.months[0].month").value(first.toString()))
                .andExpect(jsonPath("$.months[5].month").value(current.toString()))
                .andExpect(jsonPath("$.months[5].likelyScam").value(1))
                .andExpect(jsonPath("$.months[5].suspicious").value(1))
                .andExpect(jsonPath("$.months[5].noSigns").value(1))
                .andExpect(jsonPath("$.months[5].inconclusive").value(0))
                .andExpect(jsonPath("$.months[5].avoided").value(1))
                .andExpect(jsonPath("$.months[4].likelyScam").value(1))
                .andExpect(jsonPath("$.months[4].avoided").value(1))
                .andExpect(jsonPath("$.months[0].likelyScam").value(0))
                .andExpect(jsonPath("$.scamTypes[*].code").value(contains("PHISHING", "FAKE_RELATIVE")))
                .andExpect(jsonPath("$.scamTypes[*].count").value(contains(2, 1)))
                .andExpect(jsonPath("$.scamTypes[0].title")
                        .value(ScamTypes.of(ScamType.PHISHING).title()))
                .andExpect(jsonPath("$.brands[*].name").value(contains("Itaú", "Correios")))
                .andExpect(jsonPath("$.brands[*].count").value(contains(2, 1)));
    }

    @Test
    void monthsAreThoseOfBrazilAndThePeriodStartsOnTheFirstDay() throws Exception {
        Instant start = first.atDay(1).atStartOfDay(zone).toInstant();
        analysis(start, "SUSPICIOUS", "GENERIC");
        analysis(start.minusSeconds(1), "SUSPICIOUS", "GENERIC"); // the day before: out
        // the last half hour of a month in Brazil is already the next month in UTC
        YearMonth third = first.plusMonths(2);
        Instant lateNight = third.atEndOfMonth().atTime(23, 30).atZone(zone).toInstant();
        analysis(lateNight, "LIKELY_SCAM", "GENERIC");

        mvc.perform(get("/api/dashboard").session(guardian))
                .andExpect(jsonPath("$.months[0].suspicious").value(1))
                .andExpect(jsonPath("$.months[2].likelyScam").value(1))
                .andExpect(jsonPath("$.months[3].likelyScam").value(0))
                .andExpect(jsonPath("$.scamTypes[0].code").value("GENERIC"))
                .andExpect(jsonPath("$.scamTypes[0].count").value(2));
    }

    @Test
    void fromOneMonthUpToAYear() throws Exception {
        mvc.perform(get("/api/dashboard?months=24").session(guardian))
                .andExpect(jsonPath("$.months.length()").value(12))
                .andExpect(jsonPath("$.months[11].month").value(current.toString()));
        mvc.perform(get("/api/dashboard?months=0").session(guardian))
                .andExpect(jsonPath("$.months.length()").value(1))
                .andExpect(jsonPath("$.scamTypes").isEmpty())
                .andExpect(jsonPath("$.brands").isEmpty());
    }

    @Test
    void onlyTheGuardianSeesIt() throws Exception {
        mvc.perform(get("/api/dashboard").session(mom))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Só o guardião vê o painel da família."));
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    private Instant middleOf(YearMonth month) {
        return month.atDay(15).atTime(12, 0).atZone(zone).toInstant();
    }

    private UUID analysis(Instant at, String verdict, String scamType) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO analysis (id, user_id, owner_name, source, status, content_sha256, score, verdict,
                                      scam_type, created_at, completed_at, purge_at)
                VALUES (?, ?, 'Mãe', 'PASTE', 'DONE', ?, 50, ?, ?, ?, ?, ?)""",
                id,
                momId,
                "0".repeat(64),
                verdict,
                scamType,
                Timestamp.from(at),
                Timestamp.from(at),
                Timestamp.from(at.plus(Duration.of(90, ChronoUnit.DAYS))));
        return id;
    }

    private void signal(UUID analysis, String code, String subject) {
        jdbc.update("""
                INSERT INTO analysis_signal (analysis_id, detector_id, code, severity, confidence, title, why,
                                             scam_type, subject)
                VALUES (?, ?, ?, 'INFO', 1.0, 'Fala em nome de uma marca', 'Teste do painel', 'GENERIC', ?)""", analysis, code, code, subject);
    }

    private void answered(UUID analysis, String answer, Instant at) {
        jdbc.update("""
                INSERT INTO help_request (analysis_id, requester_id, automatic, status, answer, answered_by,
                                          created_at, answered_at)
                VALUES (?, ?, FALSE, 'ANSWERED', ?, ?, ?, ?)""", analysis, momId, answer, guardianId, Timestamp.from(at), Timestamp.from(at));
    }
}
