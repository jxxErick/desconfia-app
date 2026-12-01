package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Pretends to be a government site without ending in .gov.br (RF24). */
@Component
public class FakeGovDetector extends LinkFlagDetector {

    public FakeGovDetector(LinkInspector inspector) {
        super(inspector, "LINK_FAKE_GOV", Severity.HIGH, 0.9, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.fakeGov();
    }

    @Override
    String title(LinkFacts facts) {
        return "Imita site do governo";
    }

    @Override
    String why(LinkFacts facts) {
        return "O endereço usa \"gov\" no nome, mas não termina em .gov.br. Todo site do governo federal, estadual"
                + " ou municipal termina em .gov.br.";
    }
}
