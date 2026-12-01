package br.dev.erick.scamradar.analysis.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The versioned rules of analysis/combination-rules.yml. */
public final class CombinationRules {

    private static final String CATALOG = "/analysis/combination-rules.yml";

    private CombinationRules() {}

    public static List<CombinationRule> load() {
        try (InputStream yaml = CombinationRules.class.getResourceAsStream(CATALOG)) {
            if (yaml == null) {
                throw new IllegalStateException("missing " + CATALOG);
            }
            return List.copyOf(
                    YAMLMapper.builder().build().readValue(yaml, new TypeReference<List<CombinationRule>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
