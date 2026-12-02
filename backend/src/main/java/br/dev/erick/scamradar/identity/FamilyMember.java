package br.dev.erick.scamradar.identity;

import org.jspecify.annotations.Nullable;

/**
 * A member as other modules see them.
 *
 * @param autoHelp asks the guardian on their own when a result is suspicious or worse
 * @param email present only when the member wants notices by e-mail
 */
public record FamilyMember(
        long id,
        String name,
        boolean guardian,
        boolean autoHelp,
        @Nullable String email) {}
