package br.dev.erick.scamradar.identity.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** A single-use invite to join the family (RF31). The token itself is never stored, only its SHA-256. */
@Entity
@Table(name = "invite")
public class Invite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "invited_by", nullable = false)
    private long invitedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private @Nullable Instant usedAt;

    @Column(name = "used_by")
    private @Nullable Long usedBy;

    protected Invite() {}

    private Invite(String tokenHash, String name, Role role, long invitedBy, Instant now, Duration validFor) {
        this.tokenHash = tokenHash;
        this.name = name;
        this.role = role;
        this.invitedBy = invitedBy;
        this.createdAt = now;
        this.expiresAt = now.plus(validFor);
    }

    public static Invite create(
            InviteToken token, String name, Role role, long invitedBy, Instant now, Duration validFor) {
        return new Invite(token.hash(), name, role, invitedBy, now, validFor);
    }

    public long id() {
        return Objects.requireNonNull(id, "invite not saved yet");
    }

    public String name() {
        return name;
    }

    public Role role() {
        return role;
    }

    public long invitedBy() {
        return invitedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /** Marks the invite as spent by the member it created; a second use is refused. */
    public void useBy(long memberId, Instant now) {
        if (!isUsable(now)) {
            throw new IllegalStateException("invite already used or expired");
        }
        this.usedAt = now;
        this.usedBy = memberId;
    }
}
