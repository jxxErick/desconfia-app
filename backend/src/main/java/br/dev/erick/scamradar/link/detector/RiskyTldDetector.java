package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Cheap top-level domains used a lot by phishing (RF24). */
@Component
public class RiskyTldDetector extends LinkFlagDetector {

    public RiskyTldDetector(LinkInspector inspector) {
        super(inspector, "LINK_RISKY_TLD", Severity.LOW, 0.7, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.riskyTld();
    }

    @Override
    String title(LinkFacts facts) {
        return "Terminação ." + facts.url().topLevelDomain();
    }

    @Override
    String why(LinkFacts facts) {
        return "Endereços terminados em ." + facts.url().topLevelDomain()
                + " são baratos e muito usados em golpes. Bancos e órgãos do Brasil usam .com.br ou .gov.br.";
    }
}
