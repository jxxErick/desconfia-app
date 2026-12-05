package br.dev.erick.scamradar.ai.detector;

import br.dev.erick.scamradar.ai.model.ContextReading;
import br.dev.erick.scamradar.ai.service.AiClient;
import br.dev.erick.scamradar.ai.service.ContextPrompt;
import br.dev.erick.scamradar.ai.service.ContextSignals;
import br.dev.erick.scamradar.ai.service.SensitiveData;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import org.springframework.stereotype.Component;

/**
 * Claude reads the message for what the fixed rules miss: the pretext and the context (RF28). It runs after the
 * first verdict and only adds signals: AI_* codes, each with an exact excerpt of the message, worth at most p = 0.5
 * together, so the AI alone takes a message to "Suspeito" at most. Only the text goes out, with CPF, long numbers and
 * Pix codes hidden.
 */
@Component
public class AiContextDetector implements SignalDetector {

    public static final String ID = "AI_CONTEXT";

    private final AiClient ai;

    public AiContextDetector(AiClient ai) {
        this.ai = ai;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean requiresNetwork() {
        return true;
    }

    @Override
    public boolean usesAi() {
        return true;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return evidence.hasText() && ai.ready();
    }

    @Override
    public Detection detect(Evidence evidence) {
        if (!evidence.hasText()) {
            return Detection.nothing();
        }
        String sent = SensitiveData.mask(evidence.text());
        ContextReading reading = ai.ask(ContextPrompt.about(sent), ContextReading.class);
        return Detection.of(ContextSignals.from(reading, sent));
    }
}
