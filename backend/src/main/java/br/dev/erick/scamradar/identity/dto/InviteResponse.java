package br.dev.erick.scamradar.identity.dto;

import br.dev.erick.scamradar.identity.model.Invite;
import java.time.Instant;

/** An invite waiting to be used (without its token, which only the link has). */
public record InviteResponse(long id, String name, String role, Instant createdAt, Instant expiresAt) {

    public static InviteResponse of(Invite invite) {
        return new InviteResponse(
                invite.id(), invite.name(), invite.role().name(), invite.createdAt(), invite.expiresAt());
    }
}
