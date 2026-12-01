package br.dev.erick.scamradar.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Credentials(
        @NotBlank(message = "Informe o usuário") @Size(max = 60)
        String username,

        @NotBlank(message = "Informe a senha") @Size(max = 72)
        String password) {}
