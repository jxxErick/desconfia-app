package br.dev.erick.scamradar.ai.dto;

import jakarta.validation.constraints.NotNull;

/** Turns the AI on or off for the whole family. Required: an empty body never turns it off by accident. */
public record AiSettingsRequest(
        @NotNull(message = "Diga se a IA fica ligada") Boolean enabled) {}
