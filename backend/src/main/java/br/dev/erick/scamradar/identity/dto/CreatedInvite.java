package br.dev.erick.scamradar.identity.dto;

import java.time.Instant;

/** A new invite; the token is shown only here, once, to build the link. */
public record CreatedInvite(long id, String name, String role, String token, Instant expiresAt) {}
