package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.link.detector.LinkEvidence.FoundLink;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The message speaks for a brand, but the link goes to a plain site that is not the brand's and does not even use its
 * name: "Receita Federal: regularize em cpf-regulariza.com" (RF23). Weak alone, because people share news links; with
 * pressure, a combination rule makes it strong.
 */
@Component
public class UnofficialLinkDetector implements SignalDetector {

    static final String CODE = "LINK_NOT_OFFICIAL";

    private final LinkInspector inspector;
    private final Brands brands;

    public UnofficialLinkDetector(LinkInspector inspector, Brands brands) {
        this.inspector = inspector;
        this.brands = brands;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return LinkEvidence.hasLinks(evidence);
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<FoundLink> links = LinkEvidence.links(evidence, inspector);
        for (BrandMention mention : brands.mentionsIn(evidence.text())) {
            BrandInfo brand = mention.brand();
            if (brand.officialDomains().isEmpty() || insideALink(mention, links)) {
                continue;
            }
            for (FoundLink found : links) {
                if (plainForeignSite(found.facts())) {
                    return Detection.of(signal(brand, found));
                }
            }
        }
        return Detection.nothing();
    }

    // a name that only shows up inside an address is the business of the lookalike check
    private static boolean insideALink(BrandMention mention, List<FoundLink> links) {
        for (FoundLink found : links) {
            Span span = found.span();
            if (span != null && mention.start() >= span.start() && mention.end() <= span.end()) {
                return true;
            }
        }
        return false;
    }

    // official sites, imitations, shorteners and free hosting have checks of their own
    private static boolean plainForeignSite(LinkFacts facts) {
        return !facts.isOfficial() && facts.imitatedBrand() == null && !facts.shortener() && !facts.freeHosting();
    }

    private static Signal signal(BrandInfo brand, FoundLink found) {
        return new Signal(
                CODE,
                Severity.LOW,
                0.8,
                "O link não é do site de " + brand.name(),
                found.why("A mensagem fala em nome de " + brand.name() + ", mas o link leva para "
                        + found.facts().url().site() + ", que não é endereço de " + brand.name()
                        + " (o oficial é " + brand.officialDomains().getFirst() + ")."),
                found.span(),
                ScamType.PHISHING,
                brand.name());
    }
}
