package br.dev.erick.scamradar.shared.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;

class YamlCatalogTest {

    @Test
    void readsACatalog() {
        Map<String, Object> rules = YamlCatalog.read("/analysis/scam-types.yml", new TypeReference<>() {});

        assertThat(rules).containsKey("FAKE_RELATIVE");
    }

    @Test
    void failsLoudlyWhenTheCatalogIsMissing() {
        assertThatThrownBy(() -> YamlCatalog.read("/nope.yml", new TypeReference<List<String>>() {}))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("/nope.yml");
    }
}
