package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Asks to update or confirm personal data, usually through a link. */
@Component
public class DataRequestDetector extends PatternDetector {

    public DataRequestDetector(MessagePatterns patterns) {
        super(patterns, "MSG_DATA_REQUEST");
    }
}
