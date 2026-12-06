package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.payment.dto.BoletoXray;
import br.dev.erick.scamradar.payment.service.BoletoService;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * The message quotes an amount and the boleto charges another one. Also covers the blind spot of the general check
 * digit, which cannot catch every amount change by itself (RF17).
 */
@Component
public class BoletoAmountMismatchDetector implements SignalDetector {

    static final String CODE = "BOLETO_AMOUNT_MISMATCH";

    private final BoletoService boletos;

    public BoletoAmountMismatchDetector(BoletoService boletos) {
        this.boletos = boletos;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !PaymentEvidence.amounts(evidence).isEmpty()
                && !PaymentEvidence.boletos(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<BigDecimal> quoted = PaymentEvidence.amounts(evidence);
        if (quoted.isEmpty()) {
            // nothing to compare with; supports() already keeps the pipeline from asking
            return Detection.nothing();
        }
        return Detection.of(PaymentEvidence.boletos(evidence).stream()
                .map(found -> boletos.inspect(found.boleto()))
                .filter(xray -> xray.amount() != null && !PaymentEvidence.anyEquals(quoted, xray.amount()))
                .map(xray -> signal(xray, quoted.getFirst()))
                .toList());
    }

    private static Signal signal(BoletoXray xray, BigDecimal quoted) {
        NumberFormat reais = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"));
        return new Signal(
                CODE,
                Severity.MEDIUM,
                0.7,
                "Valor do boleto diferente do combinado",
                "A mensagem fala em " + reais.format(quoted) + ", mas o boleto cobra " + reais.format(xray.amount())
                        + ". Confira o valor antes de pagar.",
                null,
                ScamType.BOLETO_FRAUD);
    }
}
