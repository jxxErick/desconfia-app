package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.util.Optional;
import java.util.UUID;

/**
 * Read access to analyses for the other modules: family asks for help about one, education turns real cases into
 * quiz cards (public API of analysis).
 */
public interface AnalysisQueries {

    Optional<AnalysisOverview> overview(UUID id);

    /** The full message and summary, for the quiz to mask (RF39); never for screens. */
    Optional<AnalysisCase> caseOf(UUID id);

    /** Empty when the user may not see it: protected members see their own, guardians see the family's. */
    Optional<AnalysisOverview> visibleTo(CurrentUser user, UUID id);
}
