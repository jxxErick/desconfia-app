package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * A link that uses a brand's name (or one letter away from it) on a domain the brand does not own: "itau-seguranca.com",
 * "ltau.com" (RF23). With the brand named in the message, a combination rule makes it critical.
 */
@Component
public class LookalikeDomainDetector extends LinkFlagDetector {

    public LookalikeDomainDetector(LinkInspector inspector) {
        super(inspector, "LINK_LOOKALIKE", Severity.HIGH, 0.9, ScamType.PHISHING);
    }

    @Override
    boolean matches(LinkFacts facts) {
        return facts.imitatedBrand() != null;
    }

    @Override
    String title(LinkFacts facts) {
        return "Parece site de " + facts.imitatedBrand() + ", mas não é";
    }

    @Override
    String why(LinkFacts facts) {
        String official = facts.imitatedDomain() == null ? "" : " (o oficial é " + facts.imitatedDomain() + ")";
        return "O endereço " + facts.url().host() + " usa o nome de " + facts.imitatedBrand()
                + ", mas não pertence a ela" + official + ". É assim que roubam senha e cartão.";
    }

    @Override
    String subject(LinkFacts facts) {
        return Objects.requireNonNull(facts.imitatedBrand());
    }
}
