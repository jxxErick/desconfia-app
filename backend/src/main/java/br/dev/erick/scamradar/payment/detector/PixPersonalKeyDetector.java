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
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A company charging through a key that belongs to a person (CPF, phone, free e-mail), in a Pix code or written in the
 * message ("chave serasa.acordo@gmail.com", "a chave é o CPF do nosso gerente") (RF20).
 */
@Component
public class PixPersonalKeyDetector implements SignalDetector {

    static final String CODE = "PIX_PERSONAL_KEY_FOR_BRAND";

    // a shop that does not say its name: "o Pix da loja", "o CPF do nosso gerente"
    private static final Pattern UNNAMED_COMPANY = Pattern.compile(
            "\\b(da|na|nossa) (loja|empresa)\\b|\\b(do|da|nosso|nossa) (gerente|vendedor|vendedora|atendente|financeiro)\\b");
    private static final String SOME_COMPANY = "uma loja ou empresa";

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
        Optional<Company> company = companyIn(evidence.text());
        if (company.isEmpty()) {
            return Detection.nothing();
        }
        var keys = new ArrayList<KeyAt>();
        PaymentEvidence.pixCodes(evidence)
                .forEach(found -> keyOf(found.code().key()).ifPresent(key -> keys.add(new KeyAt(key, found.span()))));
        PaymentEvidence.keysInText(evidence).forEach(found -> keys.add(new KeyAt(found.key(), found.span())));
        return keys.stream()
                .filter(found -> PixKey.isPersonal(found.key()))
                .findFirst()
                .map(found -> Detection.of(signal(company.get(), found)))
                .orElseGet(Detection::nothing);
    }

    private Optional<Company> companyIn(String text) {
        List<BrandMention> named = brands.mentionsIn(text);
        if (!named.isEmpty()) {
            String brand = named.getFirst().brand().name();
            return Optional.of(new Company(brand, brand));
        }
        return UNNAMED_COMPANY.matcher(TextNormalizer.normalize(text)).find()
                ? Optional.of(new Company(SOME_COMPANY, null))
                : Optional.empty();
    }

    private static Optional<PixKey> keyOf(@Nullable String raw) {
        return raw == null ? Optional.empty() : PixKey.parse(raw);
    }

    private static Signal signal(Company company, KeyAt found) {
        return new Signal(
                CODE,
                Severity.HIGH,
                0.85,
                "Chave Pix de pessoa física em nome de empresa",
                "A mensagem fala em nome de " + company.name() + ", mas a chave Pix é "
                        + PixKey.label(found.key()).toLowerCase(Locale.ROOT)
                        + ". Empresa recebe por chave CNPJ ou pelo próprio app, não pela chave de uma pessoa.",
                found.span(),
                ScamType.PIX_FRAUD,
                company.brand());
    }

    /** Who charges: a brand of the catalog, or a shop without a name (no brand for the rules to quote). */
    private record Company(String name, @Nullable String brand) {}

    private record KeyAt(PixKey key, @Nullable Span span) {}
}
