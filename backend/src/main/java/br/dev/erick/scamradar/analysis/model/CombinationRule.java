package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * "When all these signals appear, and none of those, add this one" (RF09): one entry of
 * analysis/combination-rules.yml.
 */
public record CombinationRule(
        String id,
        List<String> when,
        List<String> unless,
        Severity severity,
        double confidence,
        ScamType scamType,
        String title,
        String why) {

    static final String BRAND_MENTION = "MSG_BRAND_MENTION";
    private static final String BRAND_PLACEHOLDER = "{brand}";
    private static final String SOME_BRAND = "uma empresa";

    public CombinationRule {
        when = List.copyOf(when);
        unless = List.copyOf(unless);
    }

    public boolean appliesTo(Set<String> codes) {
        return !when.isEmpty() && codes.containsAll(when) && unless.stream().noneMatch(codes::contains);
    }

    /** The signal the rule adds; {brand} becomes the brand named in the message. */
    public Signal toSignal(List<Signal> signals) {
        String brand = signals.stream()
                .filter(signal -> BRAND_MENTION.equals(signal.code()))
                .map(Signal::subject)
                .flatMap(subject -> Optional.ofNullable(subject).stream())
                .findFirst()
                .orElse(SOME_BRAND);
        return new Signal(
                id,
                severity,
                confidence,
                title.replace(BRAND_PLACEHOLDER, brand),
                why.replace(BRAND_PLACEHOLDER, brand),
                null,
                scamType);
    }
}
