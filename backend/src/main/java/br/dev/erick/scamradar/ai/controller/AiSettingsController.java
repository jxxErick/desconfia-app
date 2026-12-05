package br.dev.erick.scamradar.ai.controller;

import br.dev.erick.scamradar.ai.dto.AiSettingsRequest;
import br.dev.erick.scamradar.ai.dto.AiStatusResponse;
import br.dev.erick.scamradar.ai.service.AiSettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The AI switch, for guardians only (the route is guarded in the security configuration). */
@RestController
@RequestMapping("/api/admin/ai")
class AiSettingsController {

    private final AiSettingsService settings;

    AiSettingsController(AiSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    AiStatusResponse status() {
        return settings.status();
    }

    @PutMapping
    AiStatusResponse update(@Valid @RequestBody AiSettingsRequest body) {
        return settings.update(body);
    }
}
