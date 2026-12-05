package br.dev.erick.scamradar.education.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The guardian's edits to a real case before (or after) it goes into the quiz. */
public record CaseCardRequest(
        @NotBlank(message = "Escreva a mensagem da carta") @Size(max = 2000, message = "No máximo 2000 caracteres")
        String text,

        @NotNull(message = "Diga se é golpe ou não") Boolean scam,

        @NotBlank(message = "Explique o porquê") @Size(max = 1000, message = "No máximo 1000 caracteres")
        String explanation) {}
