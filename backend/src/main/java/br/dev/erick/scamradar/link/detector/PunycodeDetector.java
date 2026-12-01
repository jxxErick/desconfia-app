package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.springframework.stereotype.Component;

/** Letters from other alphabets disguised in the address (RF23). */
@Component
public class PunycodeDetector extends LinkFlagDetector {

    public PunycodeDetector(LinkInspector inspector) {
        super(inspector, "LINK_PUNYCODE", Severity.HIGH, 0.85, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.url().isPunycode();
    }

    @Override
    String title(LinkFacts facts) {
        return "Endereço com letras disfarçadas";
    }

    @Override
    String why(LinkFacts facts) {
        return "O endereço usa letras de outro alfabeto que parecem iguais às nossas (punycode). É um truque para imitar sites conhecidos.";
    }
}
