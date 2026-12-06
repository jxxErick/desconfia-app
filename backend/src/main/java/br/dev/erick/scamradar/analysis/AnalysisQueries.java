package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Read access to analyses for the other modules: family asks for help about one and draws the dashboard, education
 * turns real cases into quiz cards (public API of analysis).
 */
public interface AnalysisQueries {

    /** Counts only, never a message: the guardian's dashboard (RF41). */
    AnalysisFigures figuresSince(Instant from, int topBrands);

    Optional<AnalysisOverview> overview(UUID id);

    /** The full message and summary, for the quiz to mask (RF39); never for screens. */
    Optional<AnalysisCase> caseOf(UUID id);

    /** Empty when the user may not see it: protected members see their own, guardians see the family's. */
    Optional<AnalysisOverview> visibleTo(CurrentUser user, UUID id);
}
