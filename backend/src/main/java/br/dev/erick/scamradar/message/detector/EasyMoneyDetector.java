package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Easy money: paid tasks, side income, guaranteed returns. */
@Component
public class EasyMoneyDetector extends PatternDetector {

    public EasyMoneyDetector(MessagePatterns patterns) {
        super(patterns, "MSG_EASY_MONEY");
    }
}
