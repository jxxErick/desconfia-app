package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.List;
import tools.jackson.core.type.TypeReference;

/** The versioned rules of analysis/combination-rules.yml. */
public final class CombinationRules {

    private CombinationRules() {}

    public static List<CombinationRule> load() {
        return List.copyOf(
                YamlCatalog.read("/analysis/combination-rules.yml", new TypeReference<List<CombinationRule>>() {}));
    }
}
