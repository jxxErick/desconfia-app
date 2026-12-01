package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Plain http, without TLS (RF24). */
@Component
public class PlainHttpDetector extends LinkFlagDetector {

    public PlainHttpDetector(LinkInspector inspector) {
        super(inspector, "LINK_NO_TLS", Severity.LOW, 0.6, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.url().isPlainHttp() && !facts.isOfficial();
    }

    @Override
    String title(LinkFacts facts) {
        return "Link sem cadeado (http)";
    }

    @Override
    String why(LinkFacts facts) {
        return "O link começa com http:// e não com https://: os dados vão sem proteção. Banco e loja de verdade"
                + " sempre usam https.";
    }
}
