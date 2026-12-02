package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Asks for the code that came by SMS: the key to someone's WhatsApp or bank (CRITICAL). */
@Component
public class CodeRequestDetector extends PatternDetector {

    public CodeRequestDetector(MessagePatterns patterns) {
        super(patterns, "MSG_CODE_REQUEST");
    }
}
