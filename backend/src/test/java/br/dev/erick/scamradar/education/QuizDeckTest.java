package br.dev.erick.scamradar.education;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.education.model.QuizAnswer;
import br.dev.erick.scamradar.education.model.QuizDeck;
import br.dev.erick.scamradar.education.model.QuizProgress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class QuizDeckTest {

    static final Instant NOW = Instant.parse("2026-12-05T13:00:00Z");

    static QuizAnswer right(long cardId) {
        return QuizAnswer.of(1, cardId, true, true, NOW);
    }

    static QuizAnswer wrong(long cardId) {
        return QuizAnswer.of(1, cardId, true, false, NOW);
    }

    @Nested
    class NextCard {

        @Test
        void noCardsNoTurn() {
            assertThat(QuizDeck.next(List.of(), List.of(right(1)), new Random(7)))
                    .isEmpty();
        }

        @Test
        void cardsNeverSeenComeFirst() {
            List<QuizAnswer> history = List.of(wrong(1), right(2));

            for (int seed = 0; seed < 20; seed++) {
                assertThat(QuizDeck.next(List.of(1L, 2L, 3L, 4L), history, new Random(seed)))
                        .get()
                        .isIn(3L, 4L);
            }
        }

        @Test
        void playingOnShowsEveryCardBeforeRepeatingOne() {
            List<Long> deck = List.of(10L, 20L, 30L, 40L, 50L);
            List<QuizAnswer> history = new ArrayList<>();
            Set<Long> shown = new HashSet<>();
            Random random = new Random(42);

            for (int turn = 0; turn < deck.size(); turn++) {
                long card = QuizDeck.next(deck, history, random).orElseThrow();
                shown.add(card);
                history.add(right(card));
            }

            assertThat(shown).containsExactlyInAnyOrderElementsOf(deck);
        }

        @Test
        void thenTheMistakesComeBackTheOldestFirst() {
            List<QuizAnswer> history = List.of(right(1), wrong(2), wrong(3), right(4));

            assertThat(QuizDeck.next(List.of(1L, 2L, 3L, 4L), history, new Random(7)))
                    .contains(2L);
        }

        @Test
        void aMistakeFixedLaterNoLongerCounts() {
            List<QuizAnswer> history = List.of(wrong(1), right(2), right(3), right(1));

            assertThat(QuizDeck.next(List.of(1L, 2L, 3L), history, new Random(7)))
                    .as("no mistake left: the card answered longest ago")
                    .contains(2L);
        }

        @Test
        void theCardJustMissedWaitsItsTurn() {
            List<QuizAnswer> history = List.of(right(1), right(2), wrong(3));

            assertThat(QuizDeck.next(List.of(1L, 2L, 3L), history, new Random(7)))
                    .contains(1L);
        }

        @Test
        void theOnlyCardComesBack() {
            assertThat(QuizDeck.next(List.of(5L), List.of(wrong(5)), new Random(7)))
                    .contains(5L);
        }

        @Test
        void answersToCardsThatLeftTheQuizAreIgnored() {
            List<QuizAnswer> history = List.of(wrong(99), right(1), right(2));

            assertThat(QuizDeck.next(List.of(1L, 2L), history, new Random(7))).contains(1L);
        }
    }

    @Nested
    class Progress {

        @Test
        void startsAtZero() {
            assertThat(QuizProgress.of(List.of())).isEqualTo(new QuizProgress(0, 0, 0, 0));
        }

        @Test
        void theStreakCountsTheRightAnswersSinceTheLastMistake() {
            QuizProgress progress = QuizProgress.of(List.of(right(1), right(2), right(3), wrong(4), right(5)));

            assertThat(progress).isEqualTo(new QuizProgress(5, 4, 1, 3));
        }

        @Test
        void aMistakeEndsTheStreakButKeepsTheRecord() {
            QuizProgress progress = QuizProgress.of(List.of(right(1), right(2), wrong(3)));

            assertThat(progress.streak()).isZero();
            assertThat(progress.bestStreak()).isEqualTo(2);
        }
    }
}
