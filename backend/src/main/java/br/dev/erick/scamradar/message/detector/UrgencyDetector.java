package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Hurry or threat: short deadlines, blocks, "only today". */
@Component
public class UrgencyDetector extends PatternDetector {

    public UrgencyDetector(MessagePatterns patterns) {
        super(patterns, "MSG_URGENCY");
    }
}
