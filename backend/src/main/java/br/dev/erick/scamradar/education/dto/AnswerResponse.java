package br.dev.erick.scamradar.education.dto;

import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.education.model.QuizCard;
import br.dev.erick.scamradar.education.model.QuizProgress;
import org.jspecify.annotations.Nullable;

/**
 * Right or not, the right answer and why. {@code scamType} and {@code scamTitle} name the scam of the scam cards, so
 * the page can link to it in the library.
 */
public record AnswerResponse(
        boolean correct,
        boolean scam,
        @Nullable String scamType,
        @Nullable String scamTitle,
        String explanation,
        QuizProgressResponse progress) {

    public static AnswerResponse of(QuizCard card, boolean correct, QuizProgress progress) {
        ScamType type = card.scam() ? card.scamType() : null;
        return new AnswerResponse(
                correct,
                card.scam(),
                type == null ? null : type.name(),
                type == null ? null : ScamTypes.of(type).title(),
                card.explanation(),
                QuizProgressResponse.of(progress));
    }
}
