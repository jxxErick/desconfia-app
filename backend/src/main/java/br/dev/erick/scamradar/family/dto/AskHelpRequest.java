package br.dev.erick.scamradar.family.dto;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** @param note optional words for the guardian ("chegou agora, é verdade?") */
public record AskHelpRequest(
        @Size(max = 500, message = "No máximo 500 caracteres") @Nullable
        String note) {}
