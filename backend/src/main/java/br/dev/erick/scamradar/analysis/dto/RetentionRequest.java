package br.dev.erick.scamradar.analysis.dto;

import jakarta.validation.constraints.NotNull;

/** For how many days the messages keep their text, prints and x-rays: one of the options the screen offers. */
public record RetentionRequest(@NotNull Integer days) {}
