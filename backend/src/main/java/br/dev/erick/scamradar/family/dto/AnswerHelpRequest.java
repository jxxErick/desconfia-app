package br.dev.erick.scamradar.family.dto;

import br.dev.erick.scamradar.family.model.HelpAnswer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record AnswerHelpRequest(
        @NotNull(message = "Escolha a resposta") HelpAnswer answer,

        @Size(max = 500, message = "No máximo 500 caracteres") @Nullable
        String note) {}
