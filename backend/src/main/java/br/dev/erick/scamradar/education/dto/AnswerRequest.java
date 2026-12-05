package br.dev.erick.scamradar.education.dto;

import jakarta.validation.constraints.NotNull;

/** "É golpe" (true) or "Não é golpe" (false). Required: an empty body never counts as an answer. */
public record AnswerRequest(
        @NotNull(message = "Diga se é golpe ou não") Boolean saidScam) {}
