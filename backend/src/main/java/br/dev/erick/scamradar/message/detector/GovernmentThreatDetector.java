package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** A CPF, benefit or driver's license about to be blocked: the pretext of the fake government notice. */
@Component
public class GovernmentThreatDetector extends PatternDetector {

    public GovernmentThreatDetector(MessagePatterns patterns) {
        super(patterns, "MSG_GOVERNMENT_THREAT");
    }
}
