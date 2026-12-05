package br.dev.erick.scamradar.education.dto;

import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.education.model.Leftover;
import br.dev.erick.scamradar.education.model.QuizCard;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A real case for the guardian to review (RF39).
 *
 * @param status DRAFT (waiting) or APPROVED (in the quiz)
 * @param scamType the scam the analysis named, kept even when the guardian says it is not one
 * @param leftovers what still looks personal ("um telefone"): approval waits until it is gone
 */
public record CaseCardResponse(
        long id,
        String status,
        String text,
        boolean scam,
        @Nullable String scamType,
        @Nullable String scamTitle,
        String explanation,
        Instant createdAt,
        @Nullable Instant approvedAt,
        List<String> leftovers) {

    public static CaseCardResponse of(QuizCard card) {
        ScamType type = card.scamType();
        return new CaseCardResponse(
                card.id(),
                card.status().name(),
                card.text(),
                card.scam(),
                type == null ? null : type.name(),
                type == null ? null : ScamTypes.of(type).title(),
                card.explanation(),
                card.createdAt(),
                card.approvedAt(),
                card.leftovers().stream().map(Leftover::label).toList());
    }
}
