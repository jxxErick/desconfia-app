package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.identity.config.IdentityProperties;
import br.dev.erick.scamradar.identity.dto.AcceptInviteRequest;
import br.dev.erick.scamradar.identity.dto.CreatedInvite;
import br.dev.erick.scamradar.identity.dto.InvitePreview;
import br.dev.erick.scamradar.identity.dto.InviteRequest;
import br.dev.erick.scamradar.identity.dto.InviteResponse;
import br.dev.erick.scamradar.identity.model.AppUser;
import br.dev.erick.scamradar.identity.model.Invite;
import br.dev.erick.scamradar.identity.model.InviteToken;
import br.dev.erick.scamradar.identity.model.Role;
import br.dev.erick.scamradar.identity.repository.AppUserRepository;
import br.dev.erick.scamradar.identity.repository.InviteRepository;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.ConflictException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Single-use invite links: the guardian creates one, the person opens it and picks a username (RF31). */
@Service
public class InviteService {

    private static final String INVALID = "Este convite não vale mais. Peça um novo para quem convidou você.";

    private final InviteRepository invites;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final IdentityProperties properties;
    private final Clock clock;

    public InviteService(
            InviteRepository invites,
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            IdentityProperties properties,
            Clock clock) {
        this.invites = invites;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public CreatedInvite create(CurrentUser guardian, InviteRequest request) {
        var token = InviteToken.generate();
        Invite invite = invites.save(Invite.create(
                token,
                request.name().trim(),
                request.role(),
                guardian.id(),
                clock.instant(),
                Duration.ofDays(properties.inviteDays())));
        return new CreatedInvite(invite.id(), invite.name(), invite.role().name(), token.value(), invite.expiresAt());
    }

    @Transactional(readOnly = true)
    public List<InviteResponse> pending() {
        return invites.pending(clock.instant()).stream().map(InviteResponse::of).toList();
    }

    @Transactional
    public void revoke(long id) {
        Invite invite = invites.findById(id).orElseThrow(() -> NotFoundException.of("o convite"));
        if (!invite.isUsable(clock.instant())) {
            throw new ConflictException("Esse convite já foi usado ou venceu.");
        }
        invites.delete(invite);
    }

    @Transactional(readOnly = true)
    public InvitePreview preview(String token) {
        Invite invite = invites.findByTokenHash(InviteToken.hashOf(token))
                .filter(found -> found.isUsable(clock.instant()))
                .orElseThrow(() -> new NotFoundException(INVALID));
        String invitedBy = users.findById(invite.invitedBy()).map(AppUser::name).orElse("sua família");
        return new InvitePreview(invite.name(), invite.role().name(), invitedBy);
    }

    /** Creates the member and spends the invite; the caller signs them in. */
    @Transactional
    public AppUser accept(String token, AcceptInviteRequest request) {
        Instant now = clock.instant();
        Invite invite = invites.lockByTokenHash(InviteToken.hashOf(token))
                .filter(found -> found.isUsable(now))
                .orElseThrow(() -> new NotFoundException(INVALID));
        if (!request.password().equals(request.confirmation())) {
            throw new BusinessException("As senhas não conferem.");
        }
        String username = request.username().trim();
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Esse usuário já existe. Escolha outro.");
        }
        String email = blankToNull(request.email());
        String hash = passwordEncoder.encode(request.password());
        AppUser member = invite.role() == Role.GUARDIAN
                ? AppUser.guardian(username, invite.name(), email, hash, now)
                : AppUser.protectedBy(invite.invitedBy(), username, invite.name(), email, hash, now);
        users.save(member);
        invite.useBy(member.id(), now);
        return member;
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
