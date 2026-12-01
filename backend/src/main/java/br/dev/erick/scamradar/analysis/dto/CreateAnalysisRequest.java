package br.dev.erick.scamradar.analysis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAnalysisRequest(
        @NotBlank(message = "Cole ou compartilhe o que você quer analisar")
        @Size(max = 20_000, message = "Texto grande demais (máximo de 20 mil caracteres)")
        String text) {}
