package br.dev.erick.scamradar.analysis.controller;

import br.dev.erick.scamradar.analysis.dto.AnalysisCreated;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.CreateAnalysisRequest;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.model.AnalysisSource;
import br.dev.erick.scamradar.analysis.service.AnalysisService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/analyses")
class AnalysisController {

    private final AnalysisService analyses;

    AnalysisController(AnalysisService analyses) {
        this.analyses = analyses;
    }

    /** 202: the analysis runs in the background; the result arrives at /events. */
    @PostMapping
    ResponseEntity<AnalysisCreated> create(CurrentUser user, @Valid @RequestBody CreateAnalysisRequest request) {
        AnalysisCreated created = analyses.create(user, request, AnalysisSource.PASTE);
        return ResponseEntity.accepted()
                .location(URI.create("/api/analyses/" + created.id()))
                .body(created);
    }

    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(CurrentUser user, @PathVariable UUID id) {
        return analyses.follow(user, id);
    }

    @GetMapping("/{id}")
    AnalysisResponse get(CurrentUser user, @PathVariable UUID id) {
        return analyses.get(user, id);
    }

    @GetMapping
    HistoryPage history(
            CurrentUser user,
            @RequestParam(required = false) @Nullable Instant before,
            @RequestParam(defaultValue = "20") int size) {
        return analyses.history(user, before, size);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable UUID id) {
        analyses.delete(user, id);
    }
}
