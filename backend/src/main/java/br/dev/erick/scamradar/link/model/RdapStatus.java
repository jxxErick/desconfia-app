package br.dev.erick.scamradar.link.model;

/** FOUND with a registration date, NOT_FOUND (the registry does not know it) or UNKNOWN (no RDAP for it). */
public enum RdapStatus {
    FOUND,
    NOT_FOUND,
    UNKNOWN
}
