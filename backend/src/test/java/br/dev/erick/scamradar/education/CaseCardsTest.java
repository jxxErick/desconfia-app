package br.dev.erick.scamradar.education;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.service.RetentionService;
import br.dev.erick.scamradar.education.model.CardOrigin;
import br.dev.erick.scamradar.education.repository.QuizCardRepository;
import br.dev.erick.scamradar.testing.FamilySessions;
import com.jayway.jsonpath.JsonPath;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * A real case becomes a quiz card only masked and approved by a guardian (T7.3, RF39), committed for real: the draft
 * comes from the event of a finished analysis. Synthetic messages only.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CaseCardsTest {

    static final String FAKE_RELATIVE = "Oi mãe, troquei de número, aqui é a Bia. Faz um Pix de R$ 950 para a chave"
            + " 11987654321 que amanhã te devolvo";
    static final String MASKED = "Oi mãe, troquei de número, aqui é a [nome]. Faz um Pix de [valor] para a chave"
            + " [telefone] que amanhã te devolvo";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    QuizCardRepository cards;

    @Autowired
    RetentionService retention;

    @Autowired
    Clock clock;

    MockHttpSession guardian;
    MockHttpSession mom;

    @AfterEach
    void cleanUp() {
        await().atMost(Duration.ofSeconds(10))
                .until(() -> jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class) == 0);
        jdbc.update("DELETE FROM quiz_card WHERE origin = 'CASE'");
        jdbc.update("DELETE FROM help_request");
        jdbc.update("DELETE FROM analysis");
        jdbc.update("DELETE FROM invite");
        jdbc.update("UPDATE app_user SET guardian_id = NULL");
        jdbc.update("DELETE FROM app_user");
    }

    @Test
    void aSuspiciousResultBecomesAMaskedDraftOnlyGuardiansSee() throws Exception {
        family();
        analyze(mom, FAKE_RELATIVE);

        mvc.perform(get("/api/admin/quiz-cases").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("DRAFT"))
                .andExpect(jsonPath("$[0].text").value(MASKED))
                .andExpect(jsonPath("$[0].scam").value(true))
                .andExpect(jsonPath("$[0].scamType").value("FAKE_RELATIVE"))
                .andExpect(jsonPath("$[0].explanation").value(Matchers.not(Matchers.startsWith("Isto tem cara"))))
                .andExpect(jsonPath("$[0].explanation").isNotEmpty())
                .andExpect(jsonPath("$[0].leftovers").isEmpty());
        mvc.perform(get("/api/admin/quiz-cases/draft-count").session(guardian))
                .andExpect(jsonPath("$.drafts").value(1));

        mvc.perform(get("/api/admin/quiz-cases").session(mom)).andExpect(status().isForbidden());
        answer(mom, caseCardId(), true).andExpect(status().isNotFound());
    }

    @Test
    void theGuardianCleansWhatIsLeftAndPutsItIntoTheQuiz() throws Exception {
        family();
        UUID analysis = analyze(mom, FAKE_RELATIVE);
        long id = caseCardId();

        edit(id, "Oi mãe, me liga no 21 99876-5432, é urgente", true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leftovers[0]").value("um telefone"));
        mvc.perform(post("/api/admin/quiz-cases/{id}/approve", id).with(xsrf()).session(guardian))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Ainda tem um telefone na carta. Troque por [telefone] antes de pôr no quiz."));

        edit(id, "Oi mãe, me liga no [telefone], é urgente", true).andExpect(status().isOk());
        mvc.perform(post("/api/admin/quiz-cases/{id}/approve", id).with(xsrf()).session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedAt").isNotEmpty());

        answer(mom, id, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correct").value(true));
        edit(id, "Agora com fulano@example.com", true).andExpect(status().isUnprocessableContent());

        mvc.perform(delete("/api/analyses/{id}", analysis).with(xsrf()).session(mom))
                .andExpect(status().isNoContent());
        assertThat(cards.findById(id))
                .as("an approved card no longer depends on the analysis")
                .hasValueSatisfying(card -> assertThat(card.analysisId()).isNull());
    }

    @Test
    void aDraftGoesAwayWithItsAnalysis() throws Exception {
        family();
        UUID analysis = analyze(mom, FAKE_RELATIVE);

        mvc.perform(delete("/api/analyses/{id}", analysis).with(xsrf()).session(mom))
                .andExpect(status().isNoContent());

        assertThat(cards.findByOrigin(CardOrigin.CASE)).isEmpty();
    }

    @Test
    void retentionTakesTheDraftWithTheMessageAndLeavesTheCardsInTheQuiz() throws Exception {
        family();
        analyze(mom, FAKE_RELATIVE);
        long approved = caseCardId();
        mvc.perform(post("/api/admin/quiz-cases/{id}/approve", approved)
                        .with(xsrf())
                        .session(guardian))
                .andExpect(status().isOk());
        analyze(
                mom,
                "Oi pai, aqui é o Lucas, mudei de número. Preciso pagar um boleto hoje, faz um Pix de R$ 800 pra mim?");
        assertThat(cards.findByOrigin(CardOrigin.CASE)).hasSize(2);

        // due by the application's clock (fixed in tests), not the database's
        jdbc.update(
                "UPDATE analysis SET purge_at = ?",
                Timestamp.from(clock.instant().minus(Duration.ofDays(1))));
        assertThat(retention.purgeDue()).isEqualTo(2);
        await().atMost(Duration.ofSeconds(10))
                .until(() -> jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class) == 0);

        assertThat(cards.findByOrigin(CardOrigin.CASE)).singleElement().satisfies(card -> {
            assertThat(card.id()).isEqualTo(approved);
            assertThat(card.playable()).isTrue();
        });
    }

    @Test
    void theSameScamTwiceIsOneDraftAndAHarmlessMessageIsNone() throws Exception {
        family();
        analyze(mom, FAKE_RELATIVE);
        analyze(mom, FAKE_RELATIVE);
        analyze(mom, "Mãe, cheguei em casa. Amanhã passo aí no almoço.");

        assertThat(cards.findByOrigin(CardOrigin.CASE)).hasSize(1);
    }

    @Test
    void theGuardianDeletesACaseButNeverACatalogCard() throws Exception {
        family();
        analyze(mom, FAKE_RELATIVE);
        long seed = cards.findByOrigin(CardOrigin.SEED).getFirst().id();

        mvc.perform(delete("/api/admin/quiz-cases/{id}", caseCardId())
                        .with(xsrf())
                        .session(guardian))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/quiz-cases/{id}", seed).with(xsrf()).session(guardian))
                .andExpect(status().isNotFound());
        edit(seed, "Outro texto", true).andExpect(status().isNotFound());

        assertThat(cards.findByOrigin(CardOrigin.CASE)).isEmpty();
        assertThat(cards.findById(seed)).isPresent();
    }

    private void family() throws Exception {
        var family = new FamilySessions(mvc);
        guardian = family.guardian();
        mom = family.protectedMember(guardian, "Mãe", "mae");
    }

    /** Waits for the final result and for every listener of its event (the draft is made by one of them). */
    private UUID analyze(MockHttpSession session, String text) throws Exception {
        String body = mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"" + text + "\"}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        await().atMost(Duration.ofSeconds(20))
                .until(() -> Boolean.TRUE.equals(jdbc.queryForObject(
                        "SELECT completed_at IS NOT NULL FROM analysis WHERE id = ?", Boolean.class, id)));
        await().atMost(Duration.ofSeconds(20))
                .until(() -> jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class) == 0);
        return id;
    }

    private long caseCardId() {
        return cards.findByOrigin(CardOrigin.CASE).getFirst().id();
    }

    private ResultActions edit(long id, String text, boolean scam) throws Exception {
        return mvc.perform(put("/api/admin/quiz-cases/{id}", id)
                .with(xsrf())
                .session(guardian)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"" + text + "\", \"scam\": " + scam
                        + ", \"explanation\": \"Número novo pedindo dinheiro é golpe.\"}"));
    }

    private ResultActions answer(MockHttpSession session, long cardId, boolean saidScam) throws Exception {
        return mvc.perform(post("/api/quiz/cards/{cardId}/answers", cardId)
                .with(xsrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"saidScam\": " + saidScam + "}"));
    }
}
