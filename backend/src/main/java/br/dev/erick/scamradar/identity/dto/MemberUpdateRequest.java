package br.dev.erick.scamradar.identity.dto;

/** What the guardian sets for a protected member: ask for help on their own when a result is suspicious (RF32). */
public record MemberUpdateRequest(boolean autoHelp) {}
