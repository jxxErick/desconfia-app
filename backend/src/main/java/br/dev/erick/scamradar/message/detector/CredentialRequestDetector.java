package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Asks for a code, password or card data (CRITICAL). */
@Component
public class CredentialRequestDetector extends PatternDetector {

    public CredentialRequestDetector(MessagePatterns patterns) {
        super(patterns, "MSG_CREDENTIAL_REQUEST");
    }
}
