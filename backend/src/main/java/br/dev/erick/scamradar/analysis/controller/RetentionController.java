package br.dev.erick.scamradar.analysis.controller;

import br.dev.erick.scamradar.analysis.dto.RetentionRequest;
import br.dev.erick.scamradar.analysis.dto.RetentionResponse;
import br.dev.erick.scamradar.analysis.service.RetentionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** How long messages keep their text (RF44), for guardians only (the route is guarded in the security configuration). */
@RestController
@RequestMapping("/api/admin/retention")
class RetentionController {

    private final RetentionService retention;

    RetentionController(RetentionService retention) {
        this.retention = retention;
    }

    @GetMapping
    RetentionResponse status() {
        return retention.status();
    }

    @PutMapping
    RetentionResponse update(@Valid @RequestBody RetentionRequest body) {
        return retention.update(body);
    }
}
