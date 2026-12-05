package br.dev.erick.scamradar.education.controller;

import br.dev.erick.scamradar.education.dto.AnswerRequest;
import br.dev.erick.scamradar.education.dto.AnswerResponse;
import br.dev.erick.scamradar.education.dto.QuizProgressResponse;
import br.dev.erick.scamradar.education.dto.QuizTurnResponse;
import br.dev.erick.scamradar.education.service.QuizService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class QuizController {

    private final QuizService quiz;

    QuizController(QuizService quiz) {
        this.quiz = quiz;
    }

    /** 204 when there is no card to play. */
    @GetMapping("/api/quiz/next")
    ResponseEntity<QuizTurnResponse> next(CurrentUser user) {
        return quiz.next(user)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/api/quiz/cards/{cardId}/answers")
    @ResponseStatus(HttpStatus.CREATED)
    AnswerResponse answer(CurrentUser user, @PathVariable long cardId, @Valid @RequestBody AnswerRequest body) {
        return quiz.answer(user, cardId, body);
    }

    @GetMapping("/api/quiz/progress")
    QuizProgressResponse progress(CurrentUser user) {
        return quiz.progress(user);
    }
}
