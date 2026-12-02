package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** A bill or debt "with a discount" sent by message: the bait of the fake boleto (LOW). */
@Component
public class BillDiscountDetector extends PatternDetector {

    public BillDiscountDetector(MessagePatterns patterns) {
        super(patterns, "MSG_BILL_DISCOUNT");
    }
}
