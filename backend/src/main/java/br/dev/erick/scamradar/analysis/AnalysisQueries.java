package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.util.Optional;
import java.util.UUID;

/** Read access to analyses for the other modules: family asks for help about one (public API of analysis). */
public interface AnalysisQueries {

    Optional<AnalysisOverview> overview(UUID id);

    /** Empty when the user may not see it: protected members see their own, guardians see the family's. */
    Optional<AnalysisOverview> visibleTo(CurrentUser user, UUID id);
}
