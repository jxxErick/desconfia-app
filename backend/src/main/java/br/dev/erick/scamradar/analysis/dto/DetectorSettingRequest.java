package br.dev.erick.scamradar.analysis.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** On or off, and how much its signals weigh: from a quarter to double. */
public record DetectorSettingRequest(
        @NotNull Boolean enabled,

        @NotNull
        @DecimalMin(value = "0.25", message = "O peso vai de 0,25 a 2.")
        @DecimalMax(value = "2", message = "O peso vai de 0,25 a 2.")
        Double weight) {}
