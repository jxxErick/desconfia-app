package br.dev.erick.scamradar.identity.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** A family member: the guardian or someone they protect. */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String name;

    private @Nullable String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "guardian_id")
    private @Nullable Long guardianId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "auto_help", nullable = false)
    private boolean autoHelp = true;

    @Column(name = "large_text", nullable = false)
    private boolean largeText;

    @Column(name = "high_contrast", nullable = false)
    private boolean highContrast;

    @Column(name = "notify_by_email", nullable = false)
    private boolean notifyByEmail;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AppUser() {}

    private AppUser(
            String username,
            String name,
            @Nullable String email,
            Role role,
            @Nullable Long guardianId,
            String passwordHash,
            Instant now) {
        this.username = username;
        this.name = name;
        this.email = email;
        this.role = role;
        this.guardianId = guardianId;
        this.passwordHash = passwordHash;
        this.notifyByEmail = role == Role.GUARDIAN && email != null;
        this.createdAt = now;
    }

    public static AppUser guardian(
            String username, String name, @Nullable String email, String passwordHash, Instant now) {
        return new AppUser(username, name, email, Role.GUARDIAN, null, passwordHash, now);
    }

    public static AppUser protectedBy(
            long guardianId, String username, String name, @Nullable String email, String passwordHash, Instant now) {
        return new AppUser(username, name, email, Role.PROTECTED, guardianId, passwordHash, now);
    }

    public long id() {
        return Objects.requireNonNull(id, "user not saved yet");
    }

    public String username() {
        return username;
    }

    public String name() {
        return name;
    }

    public Optional<String> email() {
        return Optional.ofNullable(email);
    }

    public Role role() {
        return role;
    }

    public boolean isGuardian() {
        return role == Role.GUARDIAN;
    }

    public Optional<Long> guardianId() {
        return Optional.ofNullable(guardianId);
    }

    public String passwordHash() {
        return passwordHash;
    }

    public boolean autoHelp() {
        return autoHelp;
    }

    public boolean largeText() {
        return largeText;
    }

    public boolean highContrast() {
        return highContrast;
    }

    public boolean notifyByEmail() {
        return notifyByEmail;
    }

    public boolean isActive() {
        return active;
    }

    public Instant createdAt() {
        return createdAt;
    }

    /** Letter size and contrast, for people who see less (RNF03). */
    public void changeDisplay(boolean largeText, boolean highContrast) {
        this.largeText = largeText;
        this.highContrast = highContrast;
    }

    /** E-mails need an address: without one, they stay off. */
    public void changeEmail(@Nullable String email, boolean notifyByEmail) {
        this.email = email;
        this.notifyByEmail = notifyByEmail && email != null;
    }

    /** Ask the guardian on their own when a result is suspicious or worse (RF32). */
    public void changeAutoHelp(boolean autoHelp) {
        this.autoHelp = autoHelp;
    }

    public void deactivate() {
        this.active = false;
    }
}
