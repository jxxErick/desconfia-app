package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.link.detector.LinkEvidence.FoundLink;
import br.dev.erick.scamradar.link.service.LinkInspector;
import br.dev.erick.scamradar.link.service.UrlReputation;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** A link already listed as malicious (RF25). Only runs with a Safe Browsing key. */
@Component
public class FlaggedLinkDetector implements SignalDetector {

    static final String CODE = "LINK_FLAGGED";

    private final LinkInspector inspector;
    private final UrlReputation reputation;

    public FlaggedLinkDetector(LinkInspector inspector, UrlReputation reputation) {
        this.inspector = inspector;
        this.reputation = reputation;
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
        return reputation.isOn() && LinkEvidence.hasLinks(evidence);
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<FoundLink> links = LinkEvidence.links(evidence, inspector);
        List<String> flagged = reputation.flagged(
                links.stream().map(found -> asUrl(found.facts().url().text())).toList());
        return Detection.of(links.stream()
                .filter(found -> flagged.contains(asUrl(found.facts().url().text())))
                .map(found -> new Signal(
                        CODE,
                        Severity.CRITICAL,
                        0.95,
                        "Link já denunciado como golpe",
                        found.why("O Google Safe Browsing lista "
                                + found.facts().url().host() + " como site perigoso (golpe ou vírus). Não abra."),
                        found.span(),
                        ScamType.PHISHING,
                        found.facts().url().host()))
                .toList());
    }

    private static String asUrl(String written) {
        String lower = written.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") ? written : "http://" + written;
    }
}
