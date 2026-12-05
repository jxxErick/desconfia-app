package br.dev.erick.scamradar.education.model;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Which card comes next (RF38). Cards never seen come first, in random order; then the ones the member got wrong, the
 * oldest mistake first; then the card answered longest ago. The card just answered waits its turn, unless it is the
 * only one.
 */
public final class QuizDeck {

    private QuizDeck() {}

    public static Optional<Long> next(
            Collection<Long> playableCardIds, List<QuizAnswer> answersOldestFirst, RandomGenerator random) {
        Set<Long> playable = Set.copyOf(playableCardIds);
        if (playable.isEmpty()) {
            return Optional.empty();
        }
        // The last answer of each card, the card answered longest ago first.
        Map<Long, QuizAnswer> lastAnswers = new LinkedHashMap<>();
        for (QuizAnswer answer : answersOldestFirst) {
            if (playable.contains(answer.cardId())) {
                lastAnswers.remove(answer.cardId());
                lastAnswers.put(answer.cardId(), answer);
            }
        }
        List<Long> unseen = playableCardIds.stream()
                .distinct()
                .filter(id -> !lastAnswers.containsKey(id))
                .sorted()
                .toList();
        if (!unseen.isEmpty()) {
            return Optional.of(unseen.get(random.nextInt(unseen.size())));
        }
        long justAnswered = answersOldestFirst.getLast().cardId();
        List<QuizAnswer> waiting = lastAnswers.values().stream()
                .filter(answer -> answer.cardId() != justAnswered)
                .toList();
        if (waiting.isEmpty()) {
            return Optional.of(justAnswered);
        }
        QuizAnswer pick =
                waiting.stream().filter(answer -> !answer.correct()).findFirst().orElse(waiting.getFirst());
        return Optional.of(pick.cardId());
    }
}
