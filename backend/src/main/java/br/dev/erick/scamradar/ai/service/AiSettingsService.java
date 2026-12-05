package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.config.AiProperties;
import br.dev.erick.scamradar.ai.dto.AiSettingsRequest;
import br.dev.erick.scamradar.ai.dto.AiStatusResponse;
import br.dev.erick.scamradar.shared.service.SettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The guardian's switch for the AI (RF30). On by default: putting the token in the .env is already the owner saying
 * yes, and the result screen always tells when the text went to the AI.
 */
@Service
public class AiSettingsService {

    static final String ENABLED = "ai.enabled";

    private static final Logger log = LoggerFactory.getLogger(AiSettingsService.class);

    private final SettingService settings;
    private final AiProperties properties;
    private final DailyQuota quota;

    public AiSettingsService(SettingService settings, AiProperties properties, DailyQuota quota) {
        this.settings = settings;
        this.properties = properties;
        this.quota = quota;
    }

    public boolean enabled() {
        return settings.flag(ENABLED, true);
    }

    public void setEnabled(boolean enabled) {
        settings.put(ENABLED, Boolean.toString(enabled));
    }

    /** What the settings page shows: whether there is a token, never the token. */
    public AiStatusResponse status() {
        return new AiStatusResponse(
                properties.configured(), enabled(), quota.used(), quota.limit(), properties.model());
    }

    public AiStatusResponse update(AiSettingsRequest request) {
        setEnabled(request.enabled());
        log.info("AI turned {} by a guardian", request.enabled() ? "on" : "off");
        return status();
    }
}
