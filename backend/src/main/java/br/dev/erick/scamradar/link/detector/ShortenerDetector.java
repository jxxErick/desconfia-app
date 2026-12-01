package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Link shorteners hide the real address (RF24). */
@Component
public class ShortenerDetector extends LinkFlagDetector {

    public ShortenerDetector(LinkInspector inspector) {
        super(inspector, "LINK_SHORTENER", Severity.LOW, 0.8, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.shortener();
    }

    @Override
    String title(LinkFacts facts) {
        return "Link encurtado";
    }

    @Override
    String why(LinkFacts facts) {
        return "O link passa por um encurtador (" + facts.url().host()
                + "), que esconde o endereço de verdade. Empresas sérias mandam o endereço completo.";
    }
}
