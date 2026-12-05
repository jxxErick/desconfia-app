package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What the quiz needs to turn a real case into a card (RF39): the message as it came and the summary of the result.
 * Private content: education masks it before anyone but a guardian sees it.
 *
 * @param text null once retention purged the content
 * @param summary the explanation shown on the result, null while it is still running
 */
public record AnalysisCase(
        UUID id,
        long userId,
        @Nullable Verdict verdict,
        @Nullable ScamType scamType,
        @Nullable String text,
        @Nullable String summary) {}
