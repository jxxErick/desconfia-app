package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.link.detector.LinkEvidence.FoundLink;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;

/** A link check that needs no network: the first link that matches gets the signal. */
abstract class LinkFlagDetector implements SignalDetector {

    private final LinkInspector inspector;
    private final String code;
    private final Severity severity;
    private final double confidence;
    private final ScamType scamType;

    LinkFlagDetector(LinkInspector inspector, String code, Severity severity, double confidence, ScamType scamType) {
        this.inspector = inspector;
        this.code = code;
        this.severity = severity;
        this.confidence = confidence;
        this.scamType = scamType;
    }

    @Override
    public final String id() {
        return code;
    }

    @Override
    public final boolean supports(Evidence evidence) {
        return LinkEvidence.hasLinks(evidence);
    }

    @Override
    public final Detection detect(Evidence evidence) {
        return LinkEvidence.links(evidence, inspector).stream()
                .filter(found -> matches(found.facts()))
                .findFirst()
                .map(found -> Detection.of(signal(found)))
                .orElseGet(Detection::nothing);
    }

    abstract boolean matches(LinkFacts facts);

    abstract String title(LinkFacts facts);

    abstract String why(LinkFacts facts);

    /** What combination rules can name (the imitated brand, the host). */
    String subject(LinkFacts facts) {
        return facts.url().host();
    }

    private Signal signal(FoundLink found) {
        LinkFacts facts = found.facts();
        return new Signal(
                code,
                severity,
                confidence,
                title(facts),
                found.why(why(facts)),
                found.span(),
                scamType,
                subject(facts));
    }
}
