package br.dev.erick.scamradar.link.service;

import br.dev.erick.scamradar.link.model.RdapAnswer;

/** Who knows when a domain was registered (RDAP); tests use a fake server. */
public interface DomainRegistry {

    RdapAnswer lookup(String registrableDomain);
}
