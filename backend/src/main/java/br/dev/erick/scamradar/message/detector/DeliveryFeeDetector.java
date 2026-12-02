package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** A parcel held back or a delivery fee: the pretext of the fake delivery fee scam. */
@Component
public class DeliveryFeeDetector extends PatternDetector {

    public DeliveryFeeDetector(MessagePatterns patterns) {
        super(patterns, "MSG_DELIVERY_FEE");
    }
}
