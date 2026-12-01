package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import org.springframework.stereotype.Component;

/**
 * A bank, agency or store is named. Not a sign of scam by itself (INFO, adds nothing to the score), but combination
 * rules use it: "talks about Itaú, but the link is not Itaú's".
 */
@Component
public class BrandMentionDetector implements SignalDetector {

    static final String CODE = "MSG_BRAND_MENTION";

    private final Brands brands;

    public BrandMentionDetector(Brands brands) {
        this.brands = brands;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return evidence.hasText();
    }

    @Override
    public Detection detect(Evidence evidence) {
        return Detection.of(brands.mentionsIn(evidence.text()).stream()
                .map(BrandMentionDetector::signal)
                .toList());
    }

    private static Signal signal(BrandMention mention) {
        String name = mention.brand().name();
        return new Signal(
                CODE,
                Severity.INFO,
                1.0,
                "Fala em nome de " + name,
                "A mensagem cita " + name + ". Golpistas se passam por empresas conhecidas: confira sempre pelo app"
                        + " ou pelo site oficial, nunca por link ou telefone da mensagem.",
                new Span(mention.start(), mention.end()),
                ScamType.GENERIC,
                name);
    }
}
