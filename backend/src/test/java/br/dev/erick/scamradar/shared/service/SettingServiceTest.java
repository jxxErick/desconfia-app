package br.dev.erick.scamradar.shared.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class SettingServiceTest {

    @Autowired
    SettingService settings;

    @Test
    void storesAndChangesValues() {
        settings.put("ai.enabled", "true");
        settings.put("ai.enabled", "false");

        assertThat(settings.flag("ai.enabled", true)).isFalse();
    }

    @Test
    void fallsBackWhenMissing() {
        assertThat(settings.number("retention.days", 90)).isEqualTo(90);
        assertThat(settings.find("nope")).isEmpty();
    }

    @Test
    void createsOnlyOnce() {
        String first = settings.getOrCreate("key", () -> "a");
        String second = settings.getOrCreate("key", () -> "b");

        assertThat(first).isEqualTo("a");
        assertThat(second).isEqualTo("a");
    }
}
