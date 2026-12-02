package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** A bargain that only takes Pix: the pretext of the fake store. */
@Component
public class PixOnlyDealDetector extends PatternDetector {

    public PixOnlyDealDetector(MessagePatterns patterns) {
        super(patterns, "MSG_PIX_ONLY_DEAL");
    }
}
