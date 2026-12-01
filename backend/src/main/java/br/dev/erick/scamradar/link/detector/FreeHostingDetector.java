package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Free hosting: anyone can put a page up in minutes (RF24). */
@Component
public class FreeHostingDetector extends LinkFlagDetector {

    public FreeHostingDetector(LinkInspector inspector) {
        super(inspector, "LINK_FREE_HOSTING", Severity.LOW, 0.8, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.freeHosting() && !facts.isOfficial();
    }

    @Override
    String title(LinkFacts facts) {
        return "Site em hospedagem gratuita";
    }

    @Override
    String why(LinkFacts facts) {
        return "O site está num serviço gratuito (" + facts.url().site() + "), onde qualquer pessoa cria uma página"
                + " em minutos. Empresas grandes não usam isso para atender clientes.";
    }
}
