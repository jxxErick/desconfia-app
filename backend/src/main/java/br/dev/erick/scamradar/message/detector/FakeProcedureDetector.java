package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.message.model.MessagePatterns;
import org.springframework.stereotype.Component;

/** Procedures no bank does: test Pix, safe account, a courier picking up the card. */
@Component
public class FakeProcedureDetector extends PatternDetector {

    public FakeProcedureDetector(MessagePatterns patterns) {
        super(patterns, "MSG_FAKE_PROCEDURE");
    }
}
