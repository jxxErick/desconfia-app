package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.link.detector.LinkEvidence.FoundLink;
import br.dev.erick.scamradar.link.dto.LinkXray;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.service.DomainAgeService;
import br.dev.erick.scamradar.link.service.LinkInspector;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Draws the x-ray of every link and asks the registry how old the site is (RF22): created in the last 30 days is a
 * strong sign; in the last 6 months, a weak one. Only the domain goes out, to the registry, never to the site.
 */
@Component
public class DomainAgeDetector implements SignalDetector {

    static final String CODE = "LINK_YOUNG_DOMAIN";
    static final int VERY_YOUNG_DAYS = 30;
    static final int YOUNG_DAYS = 180;

    private final LinkInspector inspector;
    private final DomainAgeService ages;
    private final Clock clock;

    public DomainAgeDetector(LinkInspector inspector, DomainAgeService ages, Clock clock) {
        this.inspector = inspector;
        this.ages = ages;
        this.clock = clock;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean requiresNetwork() {
        return true;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return LinkEvidence.hasLinks(evidence);
    }

    @Override
    public Detection detect(Evidence evidence) {
        Instant now = clock.instant();
        var signals = new ArrayList<Signal>();
        var findings = new ArrayList<Finding>();
        for (FoundLink found : LinkEvidence.links(evidence, inspector)) {
            LinkFacts facts = found.facts();
            RdapAnswer age = ageOf(facts);
            LinkXray xray = LinkXray.of(facts, found.fromQrCode(), age, now);
            findings.add(xray);
            Long days = xray.ageDays();
            if (days != null && days < YOUNG_DAYS && !facts.isOfficial()) {
                signals.add(signal(found, days));
            }
        }
        return new Detection(List.copyOf(signals), List.copyOf(findings));
    }

    private @Nullable RdapAnswer ageOf(LinkFacts facts) {
        String domain = facts.url().registrableDomain();
        if (domain == null || facts.isOfficial()) {
            return null;
        }
        return ages.lookup(domain).orElse(null);
    }

    private static Signal signal(FoundLink found, long days) {
        boolean veryYoung = days < VERY_YOUNG_DAYS;
        String age = days <= 1 ? "ontem ou hoje" : "há " + days + " dias";
        return new Signal(
                CODE,
                veryYoung ? Severity.HIGH : Severity.LOW,
                veryYoung ? 0.85 : 0.6,
                veryYoung ? "Site criado " + age : "Site novo (criado " + age + ")",
                found.why("O endereço " + found.facts().url().registrableDomain() + " foi registrado " + age
                        + ". Golpistas criam sites novos toda semana; empresas de verdade têm sites antigos."),
                found.span(),
                ScamType.PHISHING,
                found.facts().url().registrableDomain());
    }
}
