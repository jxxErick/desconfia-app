package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** A raw IP address instead of a domain name (RF24). */
@Component
public class RawIpDetector extends LinkFlagDetector {

    public RawIpDetector(LinkInspector inspector) {
        super(inspector, "LINK_RAW_IP", Severity.LOW, 0.9, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.url().ipAddress();
    }

    @Override
    String title(LinkFacts facts) {
        return "Link com números no lugar do nome";
    }

    @Override
    String why(LinkFacts facts) {
        return "O link aponta direto para um endereço IP (" + facts.url().host()
                + "). Sites de verdade usam nome, como itau.com.br.";
    }
}
