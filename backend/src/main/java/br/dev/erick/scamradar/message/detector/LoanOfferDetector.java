package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** A loan that arrives already approved: the pretext of the fake loan that charges a fee first. */
@Component
public class LoanOfferDetector extends PatternDetector {

    public LoanOfferDetector(MessagePatterns patterns) {
        super(patterns, "MSG_LOAN_OFFER");
    }
}
