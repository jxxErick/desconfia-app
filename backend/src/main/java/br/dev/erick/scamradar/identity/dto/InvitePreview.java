package br.dev.erick.scamradar.identity.dto;

/** What the invite page shows before the person picks a username and password. */
public record InvitePreview(String name, String role, String invitedBy) {}
