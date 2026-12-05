package br.dev.erick.scamradar.education.controller;

import br.dev.erick.scamradar.education.dto.CaseCardRequest;
import br.dev.erick.scamradar.education.dto.CaseCardResponse;
import br.dev.erick.scamradar.education.dto.DraftCount;
import br.dev.erick.scamradar.education.service.CaseCardService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Real cases turned into quiz cards, for the guardians (RF39). */
@RestController
class CaseCardController {

    private final CaseCardService cases;

    CaseCardController(CaseCardService cases) {
        this.cases = cases;
    }

    @GetMapping("/api/admin/quiz-cases")
    List<CaseCardResponse> list(CurrentUser user) {
        return cases.list(user);
    }

    @GetMapping("/api/admin/quiz-cases/draft-count")
    DraftCount draftCount(CurrentUser user) {
        return cases.draftCount(user);
    }

    @PutMapping("/api/admin/quiz-cases/{id}")
    CaseCardResponse edit(CurrentUser user, @PathVariable long id, @Valid @RequestBody CaseCardRequest body) {
        return cases.edit(user, id, body);
    }

    @PostMapping("/api/admin/quiz-cases/{id}/approve")
    CaseCardResponse approve(CurrentUser user, @PathVariable long id) {
        return cases.approve(user, id);
    }

    @DeleteMapping("/api/admin/quiz-cases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable long id) {
        cases.delete(user, id);
    }
}
