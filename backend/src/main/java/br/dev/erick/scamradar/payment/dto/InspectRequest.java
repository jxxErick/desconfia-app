package br.dev.erick.scamradar.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What the user pasted: a boleto line or a "Pix copia e cola". */
public record InspectRequest(
        @NotBlank(message = "Cole a linha do boleto ou o Pix copia e cola")
        @Size(max = 2000, message = "Texto grande demais")
        String text) {}
