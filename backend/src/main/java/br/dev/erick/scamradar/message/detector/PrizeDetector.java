package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Prizes, draws and "money waiting for you". */
@Component
public class PrizeDetector extends PatternDetector {

    public PrizeDetector(MessagePatterns patterns) {
        super(patterns, "MSG_PRIZE");
    }
}
