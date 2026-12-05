package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.ContextReading;
import br.dev.erick.scamradar.ai.model.SignKind;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Turns the AI's reading into signals, checking every part of it: a known kind, an excerpt that is really in the
 * text, a known severity, a sane size. What doesn't check out is dropped. The AI never decides alone: its signals
 * weigh at most p = 0.5 together (NoisyOrScoringPolicy).
 */
public final class ContextSignals {

    static final int MAX_SIGNALS = 6;
    static final double MIN_CONFIDENCE = 0.3;
    static final int MAX_WHY = 200;

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Map<String, Severity> SEVERITIES =
            Map.of("LOW", Severity.LOW, "MEDIUM", Severity.MEDIUM, "HIGH", Severity.HIGH);

    private ContextSignals() {}

    /**
     * @param sentText the text exactly as the AI saw it (masked: same length as the original)
     */
    public static List<Signal> from(ContextReading reading, String sentText) {
        ScamType scamType = scamType(reading.scamType());
        Map<SignKind, Signal> strongest = new EnumMap<>(SignKind.class);
        for (ContextReading.Sign sign : reading.signsOrNone()) {
            Optional<SignKind> kind = SignKind.parse(String.valueOf(sign.kind()));
            if (kind.isPresent()) {
                signal(kind.get(), sign, sentText, scamType)
                        .ifPresent(signal -> strongest.merge(
                                kind.get(), signal, (a, b) -> a.confidence() >= b.confidence() ? a : b));
            }
        }
        return strongest.values().stream()
                .sorted(Comparator.comparingDouble(Signal::confidence).reversed())
                .limit(MAX_SIGNALS)
                .toList();
    }

    private static Optional<Signal> signal(SignKind kind, ContextReading.Sign sign, String text, ScamType scamType) {
        Severity severity = SEVERITIES.get(String.valueOf(sign.severity()));
        if (severity == null || !(sign.confidence() >= MIN_CONFIDENCE)) {
            return Optional.empty();
        }
        Optional<Span> span = QuoteFinder.find(text, sign.quote());
        if (span.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Signal(
                kind.code(),
                severity,
                Math.min(1.0, sign.confidence()),
                kind.title(),
                why(sign.why(), kind),
                span.get(),
                kind == SignKind.INSTRUCTIONS_TO_AI ? ScamType.GENERIC : scamType));
    }

    private static ScamType scamType(@Nullable String name) {
        return Arrays.stream(ScamType.values())
                .filter(type -> type.name().equals(name))
                .findFirst()
                .orElse(ScamType.GENERIC);
    }

    private static String why(@Nullable String why, SignKind kind) {
        String text = why == null ? "" : SPACES.matcher(why).replaceAll(" ").strip();
        if (text.isEmpty()) {
            return kind.defaultWhy();
        }
        if (text.length() <= MAX_WHY) {
            return text;
        }
        int cut = text.lastIndexOf(' ', MAX_WHY - 1);
        return text.substring(0, cut > 0 ? cut : MAX_WHY - 1) + "…";
    }
}
