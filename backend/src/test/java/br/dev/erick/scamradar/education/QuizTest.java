package br.dev.erick.scamradar.education;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.education.model.CardOrigin;
import br.dev.erick.scamradar.education.model.CardStatus;
import br.dev.erick.scamradar.education.model.QuizCard;
import br.dev.erick.scamradar.education.repository.QuizCardRepository;
import br.dev.erick.scamradar.education.service.SeedCards;
import br.dev.erick.scamradar.testing.FamilySessions;
import com.jayway.jsonpath.JsonPath;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The "Golpe ou não?" quiz (T7.2): the catalog cards, the answer and the streak of each member. */
@IntegrationTest
@AutoConfigureMockMvc
class QuizTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    QuizCardRepository cards;

    @Test
    void theCatalogIsInTheQuizOnStart() {
        assertThat(cards.findByOrigin(CardOrigin.SEED))
                .hasSameSizeAs(SeedCards.all())
                .allSatisfy(card -> assertThat(card.status()).isEqualTo(CardStatus.APPROVED));
    }

    @Test
    void aCardComesWithoutItsAnswer() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");

        mvc.perform(get("/api/quiz/next").session(mom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardId").isNumber())
                .andExpect(jsonPath("$.text").isNotEmpty())
                .andExpect(jsonPath("$.realCase").value(false))
                .andExpect(jsonPath("$.scam").doesNotExist())
                .andExpect(jsonPath("$.explanation").doesNotExist())
                .andExpect(jsonPath("$.progress.answered").value(0))
                .andExpect(jsonPath("$.progress.streak").value(0));
    }

    @Test
    void rightAnswersGrowTheStreakAndAMistakeEndsIt() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");
        QuizCard scam = seedCard("falso-parente-numero-novo");
        QuizCard harmless = seedCard("recado-do-filho");

        answer(mom, scam, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.scam").value(true))
                .andExpect(jsonPath("$.scamType").value("FAKE_RELATIVE"))
                .andExpect(jsonPath("$.scamTitle").value("Golpe do falso parente"))
                .andExpect(jsonPath("$.explanation").value(scam.explanation()))
                .andExpect(jsonPath("$.progress.streak").value(1));
        answer(mom, harmless, false)
                .andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.scam").value(false))
                .andExpect(jsonPath("$.scamType").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.scamTitle").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.progress.streak").value(2));
        answer(mom, harmless, true)
                .andExpect(jsonPath("$.correct").value(false))
                .andExpect(jsonPath("$.progress.streak").value(0));

        mvc.perform(get("/api/quiz/progress").session(mom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answered").value(3))
                .andExpect(jsonPath("$.correct").value(2))
                .andExpect(jsonPath("$.streak").value(0))
                .andExpect(jsonPath("$.bestStreak").value(2));
    }

    @Test
    void eachMemberHasTheirOwnStreak() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession guardian = family.guardian();
        MockHttpSession mom = family.protectedMember(guardian, "Mãe", "mae");

        answer(mom, seedCard("codigo-do-whatsapp"), true).andExpect(status().isCreated());

        mvc.perform(get("/api/quiz/progress").session(guardian))
                .andExpect(jsonPath("$.answered").value(0))
                .andExpect(jsonPath("$.streak").value(0));
    }

    @Test
    void everyCardComesOnceBeforeAnyRepeats() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");
        int deck = cards.findByStatus(CardStatus.APPROVED).size();
        Set<Long> shown = new HashSet<>();

        for (int turn = 0; turn < deck; turn++) {
            String body = mvc.perform(get("/api/quiz/next").session(mom))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            long cardId = ((Number) JsonPath.read(body, "$.cardId")).longValue();
            shown.add(cardId);
            mvc.perform(post("/api/quiz/cards/{cardId}/answers", cardId)
                            .with(xsrf())
                            .session(mom)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"saidScam\": true}"))
                    .andExpect(status().isCreated());
        }

        assertThat(shown).hasSize(deck);
    }

    @Test
    void anUnknownCardIsNotFound() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");

        mvc.perform(post("/api/quiz/cards/{cardId}/answers", 987654)
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"saidScam\": true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Não encontramos a carta."));
    }

    @Test
    void anEmptyAnswerIsRefused() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");

        mvc.perform(post("/api/quiz/cards/{cardId}/answers", seedCard("me-liga").id())
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nobodyPlaysWithoutSigningIn() throws Exception {
        mvc.perform(get("/api/quiz/next")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/quiz/progress")).andExpect(status().isUnauthorized());
    }

    private QuizCard seedCard(String key) {
        return cards.findByOrigin(CardOrigin.SEED).stream()
                .filter(card -> Objects.equals(card.seedKey(), key))
                .findFirst()
                .orElseThrow();
    }

    private ResultActions answer(MockHttpSession session, QuizCard card, boolean saidScam) throws Exception {
        return mvc.perform(post("/api/quiz/cards/{cardId}/answers", card.id())
                .with(xsrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"saidScam\": " + saidScam + "}"));
    }
}
