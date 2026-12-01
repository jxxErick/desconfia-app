package br.dev.erick.scamradar.link.service;

import br.dev.erick.scamradar.link.config.LinkProperties;
import br.dev.erick.scamradar.link.model.DomainInfo;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.repository.DomainInfoRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

/** Registration dates with a one-week cache in domain_info, so the same domain is asked once (RF22). */
@Service
public class DomainAgeService {

    private static final Logger log = LoggerFactory.getLogger(DomainAgeService.class);

    private final DomainInfoRepository repository;
    private final DomainRegistry registry;
    private final LinkProperties properties;
    private final Clock clock;

    public DomainAgeService(
            DomainInfoRepository repository, DomainRegistry registry, LinkProperties properties, Clock clock) {
        this.repository = repository;
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    /** Empty when RDAP is off or did not answer (the detector then counts as "not checked" only if it threw). */
    @Transactional
    public Optional<RdapAnswer> lookup(String registrableDomain) {
        if (!properties.rdapEnabled()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        Duration maxAge = Duration.ofDays(properties.cacheDays());
        Optional<DomainInfo> cached = repository.findById(registrableDomain);
        if (cached.isPresent() && cached.get().isFresh(now, maxAge)) {
            return Optional.of(cached.get().toAnswer());
        }
        try {
            RdapAnswer answer = registry.lookup(registrableDomain);
            cached.ifPresentOrElse(
                    info -> info.refresh(answer, now),
                    () -> repository.save(new DomainInfo(registrableDomain, answer, now)));
            return Optional.of(answer);
        } catch (RestClientException e) {
            log.warn("RDAP lookup failed: {}", e.getClass().getSimpleName());
            return cached.map(DomainInfo::toAnswer);
        }
    }
}
