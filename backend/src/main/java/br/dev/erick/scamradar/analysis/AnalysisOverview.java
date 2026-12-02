package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An analysis in one line, for lists in other modules.
 *
 * @param verdict null while it is still running
 * @param excerpt the start of the message, or null once the content was purged (retention)
 */
public record AnalysisOverview(
        UUID id,
        long userId,
        @Nullable Verdict verdict,
        @Nullable Integer score,
        @Nullable ScamType scamType,
        @Nullable String excerpt,
        Instant createdAt) {}
