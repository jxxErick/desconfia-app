package br.dev.erick.scamradar.family.controller;

import br.dev.erick.scamradar.family.dto.AnswerHelpRequest;
import br.dev.erick.scamradar.family.dto.AskHelpRequest;
import br.dev.erick.scamradar.family.dto.HelpRequestResponse;
import br.dev.erick.scamradar.family.dto.OpenCount;
import br.dev.erick.scamradar.family.model.HelpStatus;
import br.dev.erick.scamradar.family.service.HelpRequestService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HelpRequestController {

    private final HelpRequestService helpRequests;

    HelpRequestController(HelpRequestService helpRequests) {
        this.helpRequests = helpRequests;
    }

    @PostMapping("/api/analyses/{analysisId}/help-requests")
    @ResponseStatus(HttpStatus.CREATED)
    HelpRequestResponse ask(CurrentUser user, @PathVariable UUID analysisId, @Valid @RequestBody AskHelpRequest body) {
        return helpRequests.ask(user, analysisId, body);
    }

    /** 204 when nobody asked for help about this analysis yet. */
    @GetMapping("/api/analyses/{analysisId}/help-request")
    ResponseEntity<HelpRequestResponse> forAnalysis(CurrentUser user, @PathVariable UUID analysisId) {
        return helpRequests
                .forAnalysis(user, analysisId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/api/help-requests")
    List<HelpRequestResponse> list(CurrentUser user, @RequestParam(required = false) @Nullable HelpStatus status) {
        return helpRequests.list(user, status);
    }

    @GetMapping("/api/help-requests/open-count")
    OpenCount openCount(CurrentUser user) {
        return helpRequests.openCount(user);
    }

    @PostMapping("/api/help-requests/{id}/answer")
    HelpRequestResponse answer(CurrentUser user, @PathVariable long id, @Valid @RequestBody AnswerHelpRequest body) {
        return helpRequests.answer(user, id, body);
    }
}
