package br.dev.erick.scamradar.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record SetupRequest(
        @NotBlank(message = "Informe seu nome") @Size(max = 80, message = "No máximo 80 caracteres")
        String name,

        @NotBlank(message = "Informe o usuário")
        @Size(min = 3, max = 60, message = "Entre 3 e 60 caracteres")
        @Pattern(regexp = "[\\p{L}0-9._-]+", message = "Use letras, números, ponto, hífen ou sublinhado")
        String username,

        @Email(message = "E-mail inválido") @Size(max = 254) @Nullable
        String email,

        @NotBlank(message = "Informe a senha") @Size(min = 8, max = 72, message = "Entre 8 e 72 caracteres")
        String password,

        @NotBlank(message = "Confirme a senha") String confirmation) {}
