package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** The message quotes an amount and the Pix code carries another one (RF20). */
@Component
public class PixAmountMismatchDetector implements SignalDetector {

    static final String CODE = "PIX_AMOUNT_MISMATCH";

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !PaymentEvidence.amounts(evidence).isEmpty()
                && !PaymentEvidence.pixCodes(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<BigDecimal> quoted = PaymentEvidence.amounts(evidence);
        if (quoted.isEmpty()) {
            // nothing to compare with; supports() already keeps the pipeline from asking
            return Detection.nothing();
        }
        return Detection.of(PaymentEvidence.pixCodes(evidence).stream()
                .map(found -> found.code().amountValue())
                .filter(amount -> amount != null && !PaymentEvidence.anyEquals(quoted, amount))
                .map(amount -> signal(quoted.getFirst(), amount))
                .toList());
    }

    private static Signal signal(BigDecimal quoted, BigDecimal charged) {
        NumberFormat reais = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"));
        return new Signal(
                CODE,
                Severity.MEDIUM,
                0.7,
                "Valor do Pix diferente do combinado",
                "A mensagem fala em " + reais.format(quoted) + ", mas o Pix cobra " + reais.format(charged) + ".",
                null,
                ScamType.PIX_FRAUD);
    }
}
