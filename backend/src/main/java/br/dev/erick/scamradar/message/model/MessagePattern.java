package br.dev.erick.scamradar.message.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.shared.text.NormalizedText;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One entry of message-patterns.yml: what it means and the expressions that find it. */
public record MessagePattern(
        String code,
        Severity severity,
        double confidence,
        ScamType scamType,
        String title,
        String why,
        List<Pattern> patterns,
        List<Pattern> unless) {

    public MessagePattern {
        patterns = List.copyOf(patterns);
        unless = List.copyOf(unless);
    }

    /** The first match, highlighted where the user sees it; empty when nothing matches or an "unless" applies. */
    public Optional<Signal> findIn(NormalizedText text) {
        String folded = text.value();
        if (unless.stream().anyMatch(pattern -> pattern.matcher(folded).find())) {
            return Optional.empty();
        }
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(folded);
            if (matcher.find() && matcher.end() > matcher.start()) {
                var span = new Span(text.originalStart(matcher.start()), text.originalEnd(matcher.end()));
                return Optional.of(new Signal(code, severity, confidence, title, why, span, scamType));
            }
        }
        return Optional.empty();
    }
}
