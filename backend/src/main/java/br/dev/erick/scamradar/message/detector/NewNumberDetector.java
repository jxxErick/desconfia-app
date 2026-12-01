package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** "I changed my number": the opening of the fake relative scam. */
@Component
public class NewNumberDetector extends PatternDetector {

    public NewNumberDetector(MessagePatterns patterns) {
        super(patterns, "MSG_NEW_NUMBER");
    }
}
