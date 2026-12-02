package br.dev.erick.scamradar.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** What each member sets for themselves: letter size, contrast and e-mail notices (RNF03, RF34). */
public record PreferencesRequest(
        boolean largeText,
        boolean highContrast,
        boolean notifyByEmail,

        @Email(message = "E-mail inválido") @Size(max = 254) @Nullable
        String email) {}
