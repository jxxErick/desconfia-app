package br.dev.erick.scamradar.analysis.service;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import br.dev.erick.scamradar.testing.FamilySessions;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Retention (T8.3, RF44) over analyses written straight to the database at chosen moments; the files are written to
 * the test folder and cleaned after each test. Synthetic messages only.
 */
@IntegrationTest
@AutoConfigureMockMvc
class RetentionTest {

    static final String TEXT = "Oi mãe, troquei de número, me manda um Pix de R$ 950 hoje";
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0, 0, 0};

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

    @Autowired
    RetentionService retention;

    @Autowired
    FileStorageService storage;

    MockHttpSession guardian;
    long guardianId;
    Instant now;
    final List<UUID> written = new ArrayList<>();

    @BeforeEach
    void family() throws Exception {
        // a clean slate inside this test's transaction, which rolls back
        jdbc.update("DELETE FROM analysis");
        guardian = new FamilySessions(mvc).guardian();
        guardianId = jdbc.queryForObject("SELECT max(id) FROM app_user WHERE role = 'GUARDIAN'", Long.class);
        now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    @AfterEach
    void removeFiles() {
        written.forEach(id -> storage.deleteTree("analyses/" + id));
    }

    @Test
    void aDueAnalysisLosesTheTextThePrintsAndTheXraysAndKeepsTheVerdict() throws Exception {
        UUID due = analysis(daysAgo(91), daysAgo(1), null);
        UUID notYet = analysis(daysAgo(10), now.plus(Duration.ofDays(80)), null);
        for (UUID id : List.of(due, notYet)) {
            signal(id);
            finding(id);
            file(id);
        }

        assertThat(retention.purgeDue()).isEqualTo(1);

        mvc.perform(get("/api/analyses/{id}", due).session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value(nullValue()))
                .andExpect(jsonPath("$.purgedAt").isNotEmpty())
                .andExpect(jsonPath("$.files").isEmpty())
                .andExpect(jsonPath("$.findings").isEmpty())
                .andExpect(jsonPath("$.signals.length()").value(1))
                .andExpect(jsonPath("$.verdict").value("SUSPICIOUS"))
                .andExpect(jsonPath("$.score").value(30))
                .andExpect(jsonPath("$.summary").value("Há sinais de golpe aqui."));
        assertThat(storage.exists("analyses/" + due + "/1.png")).isFalse();
        mvc.perform(get("/api/analyses/{id}", notYet).session(guardian))
                .andExpect(jsonPath("$.text").value(TEXT))
                .andExpect(jsonPath("$.purgedAt").value(nullValue()))
                .andExpect(jsonPath("$.files.length()").value(1))
                .andExpect(jsonPath("$.findings.length()").value(1));
        assertThat(storage.exists("analyses/" + notYet + "/1.png")).isTrue();
        mvc.perform(get("/api/analyses").session(guardian))
                .andExpect(jsonPath("$.items[0].preview").value(TEXT))
                .andExpect(jsonPath("$.items[1].preview").value("(texto já apagado)"));

        assertThat(retention.purgeDue()).as("nothing left to erase").isZero();
    }

    @Test
    void theGuardianSeesWhatEachPeriodWouldEraseAndANewPeriodMovesTheDates() throws Exception {
        UUID recent = analysis(daysAgo(40), daysAgo(40).plus(Duration.ofDays(90)), null);
        UUID old = analysis(daysAgo(200), daysAgo(200).plus(Duration.ofDays(90)), null); // the job has not run yet
        analysis(daysAgo(400), daysAgo(310), daysAgo(310)); // already erased: counts for nothing

        mvc.perform(get("/api/admin/retention").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(90))
                .andExpect(jsonPath("$.options[*].days").value(org.hamcrest.Matchers.contains(30, 90, 180, 365)))
                .andExpect(jsonPath("$.options[*].erasesNow").value(org.hamcrest.Matchers.contains(2, 1, 1, 0)));

        choose(guardian, 30)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(30));

        assertThat(retention.days()).isEqualTo(30);
        assertThat(retention.purgeAt(now)).isEqualTo(now.plus(Duration.ofDays(30)));
        assertThat(purgeAtOf(recent)).isEqualTo(daysAgo(10));
        assertThat(purgeAtOf(old)).isEqualTo(daysAgo(170));
        assertThat(retention.purgeDue()).isEqualTo(2);

        choose(guardian, 365).andExpect(status().isOk());
        assertThat(purgeAtOf(recent)).as("what was erased stays erased").isEqualTo(daysAgo(10));
        mvc.perform(get("/api/admin/retention").session(guardian))
                .andExpect(jsonPath("$.days").value(365))
                .andExpect(jsonPath("$.options[*].erasesNow").value(org.hamcrest.Matchers.contains(0, 0, 0, 0)));
    }

    @Test
    void onlyTheOfferedPeriodsAndOnlyForGuardians() throws Exception {
        MockHttpSession mom = new FamilySessions(mvc).protectedMember(guardian, "Mãe", "mae");

        choose(guardian, 45)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Escolha 30, 90, 180 ou 365 dias."));
        mvc.perform(put("/api/admin/retention")
                        .with(xsrf())
                        .session(guardian)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/retention").session(mom)).andExpect(status().isForbidden());
        choose(mom, 30).andExpect(status().isForbidden());
        assertThat(retention.days()).isEqualTo(90);
    }

    private ResultActions choose(MockHttpSession session, int days) throws Exception {
        return mvc.perform(put("/api/admin/retention")
                .with(xsrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"days\": " + days + "}"));
    }

    private Instant daysAgo(int days) {
        return now.minus(Duration.ofDays(days));
    }

    private Instant purgeAtOf(UUID id) {
        Timestamp purgeAt = jdbc.queryForObject("SELECT purge_at FROM analysis WHERE id = ?", Timestamp.class, id);
        return Objects.requireNonNull(purgeAt).toInstant();
    }

    private UUID analysis(Instant createdAt, Instant purgeAt, @Nullable Instant purgedAt) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO analysis (id, user_id, owner_name, source, status, content_text, content_sha256, score,
                                      verdict, scam_type, summary, created_at, completed_at, purge_at, purged_at)
                VALUES (?, ?, 'Erick', 'PASTE', 'DONE', ?, ?, 30, 'SUSPICIOUS', 'GENERIC', 'Há sinais de golpe aqui.',
                        ?, ?, ?, ?)""",
                id,
                guardianId,
                purgedAt == null ? TEXT : null,
                "0".repeat(64),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt),
                Timestamp.from(purgeAt),
                purgedAt == null ? null : Timestamp.from(purgedAt));
        return id;
    }

    private void signal(UUID analysis) {
        jdbc.update("""
                INSERT INTO analysis_signal (analysis_id, detector_id, code, severity, confidence, title, why, scam_type,
                                             span_start, span_end)
                VALUES (?, 'MSG_NEW_NUMBER', 'MSG_NEW_NUMBER', 'HIGH', 0.9, 'Diz que trocou de número', 'Teste',
                        'FAKE_RELATIVE', 8, 26)""", analysis);
    }

    private void finding(UUID analysis) {
        jdbc.update("""
                INSERT INTO analysis_finding (analysis_id, kind, payload)
                VALUES (?, 'PIX', '{"kind": "PIX", "key": "11987654321"}'::jsonb)""", analysis);
    }

    private void file(UUID analysis) {
        String path = "analyses/" + analysis + "/1.png";
        storage.write(path, PNG);
        written.add(analysis);
        jdbc.update("""
                INSERT INTO analysis_file (analysis_id, position, name, media_type, size_bytes, sha256, path)
                VALUES (?, 1, 'print.png', 'image/png', ?, ?, ?)""", analysis, PNG.length, "0".repeat(64), path);
    }
}
