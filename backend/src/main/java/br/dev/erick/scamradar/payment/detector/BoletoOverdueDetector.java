package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.payment.service.BoletoService;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import org.springframework.stereotype.Component;

/** An overdue boleto: not a scam by itself (INFO), but worth knowing before paying (RF17). */
@Component
public class BoletoOverdueDetector implements SignalDetector {

    static final String CODE = "BOLETO_OVERDUE";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BoletoService boletos;

    public BoletoOverdueDetector(BoletoService boletos) {
        this.boletos = boletos;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !PaymentEvidence.boletos(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        return Detection.of(PaymentEvidence.boletos(evidence).stream()
                .map(found -> boletos.inspect(found.boleto()))
                .filter(xray -> xray.overdue())
                .map(xray -> new Signal(
                        CODE,
                        Severity.INFO,
                        1.0,
                        "Boleto vencido",
                        "O vencimento foi em " + DAY.format(Objects.requireNonNull(xray.dueDate()))
                                + ". Peça a segunda via atualizada pelo site ou app oficial.",
                        null,
                        ScamType.GENERIC))
                .toList());
    }
}
