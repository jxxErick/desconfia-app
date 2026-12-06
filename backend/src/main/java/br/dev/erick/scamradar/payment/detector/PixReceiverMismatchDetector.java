package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.brand.BrandCategory;
import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.payment.detector.PaymentEvidence.FoundPix;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** The message talks about a company, but the Pix pays someone else (RF20). */
@Component
public class PixReceiverMismatchDetector implements SignalDetector {

    static final String CODE = "PIX_RECEIVER_MISMATCH";

    // "é só colar no app do Itaú": a bank named right after "app do" is how the family pays, not who is speaking
    private static final Pattern APP_OF = Pattern.compile("\\b(?:app|aplicativo)(?:\\s+d[oa])?\\s+$");
    private static final int APP_CONTEXT = 20;

    private final Brands brands;

    public PixReceiverMismatchDetector(Brands brands) {
        this.brands = brands;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return evidence.hasText() && !PaymentEvidence.pixCodes(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        String text = evidence.text();
        List<BrandInfo> named = brands.mentionsIn(text).stream()
                .filter(mention -> !onlyTheAppToPayWith(text, mention))
                .map(BrandMention::brand)
                .toList();
        if (named.isEmpty()) {
            return Detection.nothing();
        }
        return Detection.of(PaymentEvidence.pixCodes(evidence).stream()
                .flatMap(found -> mismatch(found, named).stream())
                .toList());
    }

    private static boolean onlyTheAppToPayWith(String text, BrandMention mention) {
        if (mention.brand().category() != BrandCategory.BANK) {
            return false;
        }
        String before = text.substring(Math.max(0, mention.start() - APP_CONTEXT), mention.start());
        return APP_OF.matcher(before.toLowerCase(Locale.ROOT)).find();
    }

    private static Optional<Signal> mismatch(FoundPix found, List<BrandInfo> named) {
        String receiver = found.code().receiverName();
        if (receiver == null || receiver.isBlank() || named.stream().anyMatch(brand -> brand.isNamedIn(receiver))) {
            return Optional.empty();
        }
        BrandInfo brand = named.getFirst();
        // a bank may still be named only as the way to pay ("pague pelo Itaú"): less sure in that case
        double confidence = brand.category() == BrandCategory.BANK ? 0.7 : 0.85;
        return Optional.of(new Signal(
                CODE,
                Severity.HIGH,
                confidence,
                "Quem recebe não é " + brand.name(),
                "A mensagem fala em " + brand.name() + ", mas o Pix paga " + receiver
                        + ". Pague empresas só pelos canais oficiais delas.",
                found.span(),
                ScamType.PIX_FRAUD,
                brand.name()));
    }
}
