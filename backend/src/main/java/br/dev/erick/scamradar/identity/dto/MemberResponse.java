package br.dev.erick.scamradar.identity.dto;

import br.dev.erick.scamradar.identity.model.AppUser;
import org.jspecify.annotations.Nullable;

/**
 * A family member as the front sees them.
 *
 * @param guardianName who a protected member asks for help ("Perguntar pro Erick")
 */
public record MemberResponse(
        long id,
        String username,
        String name,
        @Nullable String email,
        String role,
        boolean autoHelp,
        boolean largeText,
        boolean highContrast,
        boolean notifyByEmail,
        @Nullable String guardianName) {

    public static MemberResponse of(AppUser user, @Nullable String guardianName) {
        return new MemberResponse(
                user.id(),
                user.username(),
                user.name(),
                user.email().orElse(null),
                user.role().name(),
                user.autoHelp(),
                user.largeText(),
                user.highContrast(),
                user.notifyByEmail(),
                guardianName);
    }
}
