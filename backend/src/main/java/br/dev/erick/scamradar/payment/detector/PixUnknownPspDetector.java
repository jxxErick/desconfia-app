package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.brand.BrandCategory;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;

/**
 * A dynamic Pix code whose charge is served by a site that is neither a bank nor a known payment gateway. Weak on its
 * own (MEDIUM, low confidence); it counts together with other signals (RF20).
 */
@Component
public class PixUnknownPspDetector implements SignalDetector {

    static final String CODE = "PIX_UNKNOWN_PSP_URL";

    private final Brands brands;
    private final List<String> knownGateways;

    public PixUnknownPspDetector(Brands brands) {
        this.brands = brands;
        this.knownGateways = YamlCatalog.read("/payment/known-psps.yml", new TypeReference<List<String>>() {});
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return PaymentEvidence.pixCodes(evidence).stream()
                .anyMatch(found -> found.code().isDynamic());
    }

    @Override
    public Detection detect(Evidence evidence) {
        return Detection.of(PaymentEvidence.pixCodes(evidence).stream()
                .filter(found -> found.code().isDynamic())
                .map(found -> host(Objects.requireNonNull(found.code().url())))
                .filter(host -> !known(host))
                .map(host -> new Signal(
                        CODE,
                        Severity.MEDIUM,
                        0.5,
                        "QR dinâmico de um site desconhecido",
                        "O valor e o recebedor deste Pix vêm de " + host + ", que não é de um banco nem de um"
                                + " intermediador conhecido. Confira o nome de quem recebe no app do banco.",
                        null,
                        ScamType.PIX_FRAUD,
                        host))
                .toList());
    }

    private boolean known(String host) {
        boolean bank = brands.all().stream()
                .filter(brand -> brand.category() == BrandCategory.BANK)
                .anyMatch(brand -> brand.ownsHost(host));
        return bank || knownGateways.stream().anyMatch(domain -> host.equals(domain) || host.endsWith("." + domain));
    }

    private static String host(String url) {
        String withoutScheme = url.replaceFirst("(?i)^https?://", "");
        int slash = withoutScheme.indexOf('/');
        return (slash < 0 ? withoutScheme : withoutScheme.substring(0, slash)).toLowerCase(Locale.ROOT);
    }
}
