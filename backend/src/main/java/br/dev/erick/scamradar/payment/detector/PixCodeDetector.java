package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.payment.detector.PaymentEvidence.FoundPix;
import br.dev.erick.scamradar.payment.dto.PixXray;
import br.dev.erick.scamradar.payment.service.PixService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Draws the x-ray of every Pix code found and flags a CRC that does not match: the code was edited (RF19, RF20). */
@Component
public class PixCodeDetector implements SignalDetector {

    static final String CODE = "PIX_CRC_INVALID";

    private final PixService pix;

    public PixCodeDetector(PixService pix) {
        this.pix = pix;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !PaymentEvidence.pixCodes(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        var signals = new ArrayList<Signal>();
        var findings = new ArrayList<Finding>();
        for (FoundPix found : PaymentEvidence.pixCodes(evidence)) {
            PixXray xray = pix.inspect(found.code());
            findings.add(xray);
            if (!xray.crcValid()) {
                signals.add(new Signal(
                        CODE,
                        Severity.HIGH,
                        0.9,
                        "Código Pix alterado",
                        "O código de verificação (CRC) do Pix não confere: alguém mexeu no código ou ele está"
                                + " incompleto. Não pague.",
                        found.span(),
                        ScamType.PIX_FRAUD));
            }
        }
        return new Detection(List.copyOf(signals), List.copyOf(findings));
    }
}
