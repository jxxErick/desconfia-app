package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;

/** The versioned rules of analysis/combination-rules.yml. */
public final class CombinationRules {

    private CombinationRules() {}

    public static List<CombinationRule> load() {
        return YamlCatalog.read("/analysis/combination-rules.yml", new TypeReference<List<Entry>>() {}).stream()
                .map(Entry::toRule)
                .toList();
    }

    /** The rule as written in YAML, where "unless" is optional. */
    record Entry(
            String id,
            List<String> when,
            @Nullable List<String> unless,
            Severity severity,
            double confidence,
            ScamType scamType,
            String title,
            String why) {

        CombinationRule toRule() {
            return new CombinationRule(
                    id, when, unless == null ? List.of() : unless, severity, confidence, scamType, title, why);
        }
    }
}
