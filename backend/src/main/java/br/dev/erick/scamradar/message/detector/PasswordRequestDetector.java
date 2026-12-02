package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Asks for a password or card data (CRITICAL); the other signals say which scam it serves. */
@Component
public class PasswordRequestDetector extends PatternDetector {

    public PasswordRequestDetector(MessagePatterns patterns) {
        super(patterns, "MSG_PASSWORD_REQUEST");
    }
}
