package br.dev.erick.scamradar.identity.dto;

import br.dev.erick.scamradar.identity.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Who is being invited: the name the guardian knows them by, and whether they protect or are protected. */
public record InviteRequest(
        @NotBlank(message = "Informe o nome") @Size(max = 80, message = "No máximo 80 caracteres")
        String name,

        @NotNull(message = "Escolha o papel") Role role) {}
