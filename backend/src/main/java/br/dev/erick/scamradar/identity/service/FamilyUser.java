package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import br.dev.erick.scamradar.shared.security.CurrentUserPrincipal;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** The security principal; other modules only see it as a {@link CurrentUserPrincipal}. */
public final class FamilyUser extends User implements CurrentUserPrincipal {

    private static final long serialVersionUID = 1L;

    private final CurrentUser currentUser;

    FamilyUser(AppUser user) {
        super(
                user.username(),
                user.passwordHash(),
                user.isActive(),
                true,
                true,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
        this.currentUser = new CurrentUser(user.id(), user.name(), user.isGuardian());
    }

    @Override
    public CurrentUser currentUser() {
        return currentUser;
    }
}
