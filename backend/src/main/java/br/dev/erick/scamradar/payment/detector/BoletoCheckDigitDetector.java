package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.payment.detector.PaymentEvidence.FoundBoleto;
import br.dev.erick.scamradar.payment.dto.BoletoXray;
import br.dev.erick.scamradar.payment.service.BoletoService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Draws the x-ray of every boleto found and flags check digits that do not add up (RF15-RF17). */
@Component
public class BoletoCheckDigitDetector implements SignalDetector {

    static final String CODE = "BOLETO_CHECK_DIGIT";

    private final BoletoService boletos;

    public BoletoCheckDigitDetector(BoletoService boletos) {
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
        var signals = new ArrayList<Signal>();
        var findings = new ArrayList<Finding>();
        for (FoundBoleto found : PaymentEvidence.boletos(evidence)) {
            BoletoXray xray = boletos.inspect(found.boleto(), found.barsConfirmed());
            findings.add(xray);
            if (!xray.valid()) {
                signals.add(new Signal(
                        CODE,
                        Severity.HIGH,
                        0.9,
                        "Os números do boleto não batem",
                        "Os dígitos verificadores não fecham a conta: a linha foi digitada errado ou alterada."
                                + " Não pague; peça a segunda via no site oficial.",
                        found.span(),
                        ScamType.BOLETO_FRAUD));
            }
        }
        return new Detection(List.copyOf(signals), List.copyOf(findings));
    }
}
