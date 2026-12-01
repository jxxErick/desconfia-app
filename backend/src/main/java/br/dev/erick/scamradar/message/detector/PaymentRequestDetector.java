package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Asks for a Pix, a transfer or a payment. */
@Component
public class PaymentRequestDetector extends PatternDetector {

    public PaymentRequestDetector(MessagePatterns patterns) {
        super(patterns, "MSG_PAYMENT_REQUEST");
    }
}
