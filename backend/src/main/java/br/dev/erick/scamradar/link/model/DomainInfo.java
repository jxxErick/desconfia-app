package br.dev.erick.scamradar.link.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** The RDAP answer for a domain, cached so the same domain is not asked again for a week (RF22). */
@Entity
@Table(name = "domain_info")
public class DomainInfo {

    @Id
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RdapStatus status;

    @Column(name = "registered_at")
    private @Nullable Instant registeredAt;

    @Column(name = "rdap_server")
    private @Nullable String rdapServer;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    protected DomainInfo() {}

    public DomainInfo(String domain, RdapAnswer answer, Instant now) {
        this.domain = domain;
        this.fetchedAt = now;
        this.status = answer.status();
        this.registeredAt = answer.registeredAt();
        this.rdapServer = answer.server();
    }

    public void refresh(RdapAnswer answer, Instant now) {
        this.status = answer.status();
        this.registeredAt = answer.registeredAt();
        this.rdapServer = answer.server();
        this.fetchedAt = now;
    }

    public boolean isFresh(Instant now, Duration maxAge) {
        return fetchedAt.plus(maxAge).isAfter(now);
    }

    public RdapAnswer toAnswer() {
        return new RdapAnswer(status, registeredAt, rdapServer);
    }
}
