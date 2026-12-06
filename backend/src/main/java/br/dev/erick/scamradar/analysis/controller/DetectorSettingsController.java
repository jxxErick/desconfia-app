package br.dev.erick.scamradar.analysis.controller;

import br.dev.erick.scamradar.analysis.dto.DetectorSettingRequest;
import br.dev.erick.scamradar.analysis.dto.DetectorSettingResponse;
import br.dev.erick.scamradar.analysis.service.DetectorSettingsService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Detectors on and off, and their weights (RF43), for guardians only (guarded in the security configuration). */
@RestController
@RequestMapping("/api/admin/detectors")
class DetectorSettingsController {

    private final DetectorSettingsService settings;

    DetectorSettingsController(DetectorSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    List<DetectorSettingResponse> list() {
        return settings.list();
    }

    @PutMapping("/{id}")
    DetectorSettingResponse update(@PathVariable String id, @Valid @RequestBody DetectorSettingRequest body) {
        return settings.update(id, body);
    }
}
