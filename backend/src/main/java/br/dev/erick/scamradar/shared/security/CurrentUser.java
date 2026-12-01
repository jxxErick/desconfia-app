package br.dev.erick.scamradar.shared.security;

import java.io.Serializable;

/** Who is calling. Controllers receive it as a parameter; services use it for authorization. */
public record CurrentUser(long id, String name, boolean guardian) implements Serializable {}
