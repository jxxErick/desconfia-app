package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.payment.model.PixKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A company charging through a key that belongs to a person (CPF, phone, free e-mail), in a Pix code or written in the
 * message ("chave serasa.acordo@gmail.com") (RF20).
 */
@Component
public class PixPersonalKeyDetector implements SignalDetector {

    static final String CODE = "PIX_PERSONAL_KEY_FOR_BRAND";

    private final Brands brands;

    public PixPersonalKeyDetector(Brands brands) {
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
        List<BrandMention> named = brands.mentionsIn(evidence.text());
        if (named.isEmpty()) {
            return Detection.nothing();
        }
        String brand = named.getFirst().brand().name();
        var keys = new ArrayList<KeyAt>();
        PaymentEvidence.pixCodes(evidence)
                .forEach(found -> keyOf(found.code().key()).ifPresent(key -> keys.add(new KeyAt(key, found.span()))));
        PaymentEvidence.keysInText(evidence).forEach(found -> keys.add(new KeyAt(found.key(), found.span())));
        return keys.stream()
                .filter(found -> PixKey.isPersonal(found.key()))
                .findFirst()
                .map(found -> Detection.of(signal(brand, found)))
                .orElseGet(Detection::nothing);
    }

    private static Optional<PixKey> keyOf(@Nullable String raw) {
        return raw == null ? Optional.empty() : PixKey.parse(raw);
    }

    private static Signal signal(String brand, KeyAt found) {
        return new Signal(
                CODE,
                Severity.HIGH,
                0.85,
                "Chave Pix de pessoa física em nome de empresa",
                "A mensagem fala em " + brand + ", mas a chave Pix é "
                        + PixKey.label(found.key()).toLowerCase(java.util.Locale.ROOT)
                        + ". Empresa recebe por chave CNPJ ou pelo próprio app, não pela chave de uma pessoa.",
                found.span(),
                ScamType.PIX_FRAUD,
                brand);
    }

    private record KeyAt(PixKey key, @Nullable Span span) {}
}
