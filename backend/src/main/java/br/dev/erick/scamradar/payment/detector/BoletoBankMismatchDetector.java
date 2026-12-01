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
import br.dev.erick.scamradar.payment.detector.PaymentEvidence.FoundBoleto;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.service.BankService;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The message (or the PDF) talks about one bank, but the boleto pays another: in a tampered boleto the first three
 * digits, the bank, are the first thing to change (RF17).
 */
@Component
public class BoletoBankMismatchDetector implements SignalDetector {

    static final String CODE = "BOLETO_BANK_MISMATCH";

    private final Brands brands;
    private final BankService banks;

    public BoletoBankMismatchDetector(Brands brands, BankService banks) {
        this.brands = brands;
        this.banks = banks;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return evidence.hasText() && !PaymentEvidence.boletos(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<BrandInfo> namedBanks = brands.mentionsIn(evidence.text()).stream()
                .map(BrandMention::brand)
                .filter(brand -> brand.category() == BrandCategory.BANK)
                .toList();
        if (namedBanks.isEmpty()) {
            return Detection.nothing();
        }
        return Detection.of(PaymentEvidence.boletos(evidence).stream()
                .flatMap(found -> mismatch(found, namedBanks).stream())
                .toList());
    }

    private Optional<Signal> mismatch(FoundBoleto found, List<BrandInfo> namedBanks) {
        if (!(found.boleto() instanceof ParsedBoleto.BankSlip slip)) {
            return Optional.empty();
        }
        String code = slip.line().bankCode();
        if (namedBanks.stream().anyMatch(bank -> bank.usesBankCode(code))) {
            return Optional.empty();
        }
        String named = namedBanks.getFirst().name();
        String payee = banks.nameOf(code).orElse("desconhecido");
        return Optional.of(new Signal(
                CODE,
                Severity.HIGH,
                0.85,
                "O boleto é de outro banco",
                "A mensagem fala em " + named + ", mas o boleto é pago para o banco " + code + " (" + payee
                        + "). Em boleto adulterado, os primeiros números, que indicam o banco, são trocados.",
                found.span(),
                ScamType.BOLETO_FRAUD,
                named));
    }
}
