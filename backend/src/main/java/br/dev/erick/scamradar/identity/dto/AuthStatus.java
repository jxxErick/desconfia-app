package br.dev.erick.scamradar.identity.dto;

import org.jspecify.annotations.Nullable;

/** What the front needs to boot: is there a guardian yet, and who is signed in. */
public record AuthStatus(boolean setupRequired, @Nullable MemberResponse user) {

    public static AuthStatus anonymous(boolean setupRequired) {
        return new AuthStatus(setupRequired, null);
    }

    public static AuthStatus signedIn(MemberResponse user) {
        return new AuthStatus(false, user);
    }
}
