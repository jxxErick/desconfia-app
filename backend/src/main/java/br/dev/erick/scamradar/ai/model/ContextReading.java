package br.dev.erick.scamradar.ai.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The AI's reading of a message, as it answered (checked again before use: the answer is never trusted as is).
 *
 * @param scamType a {@code ScamType} name, or NONE
 * @param signs the warning signs, each with an exact excerpt of the message
 */
public record ContextReading(
        @Nullable String scamType, @Nullable List<Sign> signs) {

    /**
     * @param kind a {@link SignKind} name
     * @param quote the excerpt of the message where the sign is, copied as is
     * @param why one short sentence in simple Portuguese
     * @param severity LOW, MEDIUM or HIGH
     * @param confidence 0 to 1
     */
    public record Sign(
            @Nullable String kind,
            @Nullable String quote,
            @Nullable String why,
            @Nullable String severity,
            double confidence) {}

    public List<Sign> signsOrNone() {
        return signs == null ? List.of() : signs;
    }
}
