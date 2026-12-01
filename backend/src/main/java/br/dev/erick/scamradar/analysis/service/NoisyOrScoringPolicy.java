package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.model.VerdictBands;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Independent evidence adds up as a noisy-OR: score = 100 x (1 - prod(1 - p)), with p = base(severity) x confidence x
 * detector weight (docs/02-design.md §5). Monotonic: a new signal never lowers the score.
 */
@Component
public class NoisyOrScoringPolicy implements RiskScoringPolicy {

    static final int CRITICAL_FLOOR = 85;
    static final double CRITICAL_FLOOR_CONFIDENCE = 0.8;
    static final double AI_CAP = 0.5;
    private static final String AI_PREFIX = "AI_";
    private static final double MAX_P = 0.99;
    private static final double ROUNDING_EPSILON = 1e-9;

    @Override
    public RiskAssessment assess(
            List<Signal> signals, Map<String, Double> weights, boolean hasContent, int applicable, int failed) {
        if (!hasContent) {
            return new RiskAssessment(0, Verdict.INCONCLUSIVE, ScamType.GENERIC);
        }
        int score = score(signals, weights);
        Verdict verdict = VerdictBands.of(score);
        boolean halfNotChecked = applicable > 0 && failed * 2 >= applicable;
        if (halfNotChecked && verdict != Verdict.LIKELY_SCAM) {
            verdict = Verdict.INCONCLUSIVE;
        }
        return new RiskAssessment(score, verdict, mainScamType(signals, weights));
    }

    private static int score(List<Signal> signals, Map<String, Double> weights) {
        // the strongest signal of each code counts once; AI signals are combined apart and capped
        Map<String, Double> strongestByCode = new HashMap<>();
        for (Signal signal : signals) {
            strongestByCode.merge(signal.code(), probability(signal, weights), Math::max);
        }
        double notScam = 1.0;
        double aiNotScam = 1.0;
        for (Map.Entry<String, Double> entry : strongestByCode.entrySet()) {
            if (entry.getKey().startsWith(AI_PREFIX)) {
                aiNotScam *= 1 - entry.getValue();
            } else {
                notScam *= 1 - entry.getValue();
            }
        }
        notScam *= 1 - Math.min(AI_CAP, 1 - aiNotScam);
        // the epsilon keeps 0.35 x 0.9 = 0.31499... from rounding down because of floating point
        int score = (int) Math.round(100 * (1 - notScam) + ROUNDING_EPSILON);
        boolean strongCritical = signals.stream()
                .anyMatch(signal -> signal.severity() == Severity.CRITICAL
                        && signal.confidence() >= CRITICAL_FLOOR_CONFIDENCE
                        && !signal.code().startsWith(AI_PREFIX));
        return Math.min(100, strongCritical ? Math.max(score, CRITICAL_FLOOR) : score);
    }

    static double probability(Signal signal, Map<String, Double> weights) {
        double weight = weights.getOrDefault(signal.code(), 1.0);
        return Math.min(MAX_P, base(signal.severity()) * signal.confidence() * Math.max(0, weight));
    }

    private static double base(Severity severity) {
        return switch (severity) {
            case INFO -> 0.0;
            case LOW -> 0.15;
            case MEDIUM -> 0.35;
            case HIGH -> 0.60;
            case CRITICAL -> 0.90;
        };
    }

    private static ScamType mainScamType(List<Signal> signals, Map<String, Double> weights) {
        return signals.stream()
                .filter(signal -> signal.scamType() != ScamType.GENERIC)
                .filter(signal -> probability(signal, weights) > 0)
                .max(Comparator.comparingDouble(signal -> probability(signal, weights)))
                .map(Signal::scamType)
                .orElse(ScamType.GENERIC);
    }
}
