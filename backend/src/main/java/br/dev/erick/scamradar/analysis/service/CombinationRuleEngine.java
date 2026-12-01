package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.CombinationRule;
import br.dev.erick.scamradar.analysis.model.CombinationRules;
import br.dev.erick.scamradar.analysis.spi.Signal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Reads only "when all these codes appear, add this signal"; the rules themselves live in YAML (open/closed). */
@Component
public class CombinationRuleEngine {

    private final List<CombinationRule> rules;

    public CombinationRuleEngine() {
        this(CombinationRules.load());
    }

    CombinationRuleEngine(List<CombinationRule> rules) {
        this.rules = List.copyOf(rules);
    }

    /** The extra signals the rules add (never removes or changes the detectors' own signals). */
    public List<Signal> combine(List<Signal> signals) {
        Set<String> codes = signals.stream().map(Signal::code).collect(Collectors.toSet());
        return rules.stream()
                .filter(rule -> rule.appliesTo(codes))
                .filter(rule -> !codes.contains(rule.id()))
                .map(rule -> rule.toSignal(signals))
                .toList();
    }
}
