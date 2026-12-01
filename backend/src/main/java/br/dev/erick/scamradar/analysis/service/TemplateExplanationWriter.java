package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.ScamTypeInfo;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.ExplanationWriter;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The explanation that is always there: plain-language text built from the strongest signal (RF12, plan B of RF29). */
@Component
public class TemplateExplanationWriter implements ExplanationWriter {

    static final int PRIORITY = 0;

    private static final List<String> NO_SIGNS_ADVICE = List.of(
            "Se a mensagem pedir dinheiro, senha ou dados, confirme por outro caminho antes.",
            "Na dúvida, pergunte para o guardião.");
    private static final List<String> INCONCLUSIVE_ADVICE =
            List.of("Não pague nem passe dados enquanto tiver dúvida.", "Pergunte para o guardião.");

    @Override
    public int priority() {
        return PRIORITY;
    }

    @Override
    public Optional<Explanation> write(ExplanationRequest request) {
        ScamTypeInfo scam = ScamTypes.of(request.scamType());
        String reason = strongest(request.signals()).map(Signal::why).orElse("");
        return Optional.of(
                switch (request.verdict()) {
                    case LIKELY_SCAM ->
                        new Explanation(
                                "Isto tem cara de golpe (" + scam.title().toLowerCase(java.util.Locale.ROOT) + "). "
                                        + reason,
                                scam.whatToDo(),
                                false);
                    case SUSPICIOUS -> new Explanation("Há sinais de golpe aqui. " + reason, scam.whatToDo(), false);
                    case NO_SIGNS ->
                        new Explanation(
                                "Não encontramos sinais de golpe. Isso não garante que é seguro: golpes novos"
                                        + " aparecem toda semana.",
                                NO_SIGNS_ADVICE,
                                false);
                    case INCONCLUSIVE ->
                        new Explanation(
                                "Não deu para analisar direito desta vez. Algumas verificações não responderam.",
                                INCONCLUSIVE_ADVICE,
                                false);
                });
    }

    private static Optional<Signal> strongest(List<Signal> signals) {
        return signals.stream()
                .filter(signal -> signal.severity() != Severity.INFO)
                .max(Comparator.comparing(Signal::severity).thenComparingDouble(Signal::confidence));
    }
}
