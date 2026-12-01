package br.dev.erick.scamradar.identity.dto;

import br.dev.erick.scamradar.identity.model.AppUser;
import org.jspecify.annotations.Nullable;

public record MemberResponse(
        long id,
        String username,
        String name,
        @Nullable String email,
        String role,
        boolean autoHelp,
        boolean largeText,
        boolean notifyByEmail) {

    public static MemberResponse of(AppUser user) {
        return new MemberResponse(
                user.id(),
                user.username(),
                user.name(),
                user.email().orElse(null),
                user.role().name(),
                user.autoHelp(),
                user.largeText(),
                user.notifyByEmail());
    }
}
