package br.dev.erick.scamradar.link.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** What a registry said about a domain. */
public record RdapAnswer(
        RdapStatus status,
        @Nullable Instant registeredAt,
        @Nullable String server) {

    public static RdapAnswer unknown() {
        return new RdapAnswer(RdapStatus.UNKNOWN, null, null);
    }

    public static RdapAnswer notFound(String server) {
        return new RdapAnswer(RdapStatus.NOT_FOUND, null, server);
    }
}
