package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.shared.service.SettingService;
import org.springframework.stereotype.Service;

/**
 * The guardian's switch for the AI (RF30). On by default: putting the token in the .env is already the owner saying
 * yes, and the result screen always tells when the text went to the AI.
 */
@Service
public class AiSettingsService {

    static final String ENABLED = "ai.enabled";

    private final SettingService settings;

    public AiSettingsService(SettingService settings) {
        this.settings = settings;
    }

    public boolean enabled() {
        return settings.flag(ENABLED, true);
    }

    public void setEnabled(boolean enabled) {
        settings.put(ENABLED, Boolean.toString(enabled));
    }
}
