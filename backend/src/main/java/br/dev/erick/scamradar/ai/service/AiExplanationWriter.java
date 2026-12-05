package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.WrittenExplanation;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.ExplanationWriter;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * The explanation in the AI's words (RF29), ahead of the template. Only for "Suspeito" and "Provável golpe", where the
 * AI explains a verdict it can't change: "Sem sinais" and "Inconclusivo" keep the template, which never calls a
 * message safe. A message that gives orders to robots keeps it too. The answer goes through {@link ExplanationCheck};
 * one that fails it, or an AI that fails, leaves the template (ExplanationService).
 */
@Component
public class AiExplanationWriter implements ExplanationWriter {

    static final int PRIORITY = 10;
    static final Set<String> ORDERS_TO_ROBOTS = Set.of("AI_INJECTION", "MSG_AI_INSTRUCTIONS");

    private final AiClient ai;

    public AiExplanationWriter(AiClient ai) {
        this.ai = ai;
    }

    @Override
    public int priority() {
        return PRIORITY;
    }

    @Override
    public Optional<Explanation> write(ExplanationRequest request) {
        if (!worthAsking(request)) {
            return Optional.empty();
        }
        String sent = SensitiveData.mask(request.text());
        WrittenExplanation answer = ai.ask(
                ExplanationPrompt.about(request, ScamTypes.of(request.scamType()), sent), WrittenExplanation.class);
        return ExplanationCheck.check(answer);
    }

    private boolean worthAsking(ExplanationRequest request) {
        return (request.verdict() == Verdict.SUSPICIOUS || request.verdict() == Verdict.LIKELY_SCAM)
                && !request.text().isBlank()
                && request.signals().stream().noneMatch(signal -> ORDERS_TO_ROBOTS.contains(signal.code()))
                && ai.ready();
    }
}
