package br.dev.erick.scamradar.education.dto;

import br.dev.erick.scamradar.education.model.QuizCard;
import br.dev.erick.scamradar.education.model.QuizProgress;

/** The card to judge now (without the answer) and how the member is doing so far. */
public record QuizTurnResponse(long cardId, String text, QuizProgressResponse progress) {

    public static QuizTurnResponse of(QuizCard card, QuizProgress progress) {
        return new QuizTurnResponse(card.id(), card.text(), QuizProgressResponse.of(progress));
    }
}
