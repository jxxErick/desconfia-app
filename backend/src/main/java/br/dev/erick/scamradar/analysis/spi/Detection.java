package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** The result of one detector: signals for the score and findings for the x-ray. */
public record Detection(List<Signal> signals, List<Finding> findings) {

    public Detection {
        signals = List.copyOf(signals);
        findings = List.copyOf(findings);
    }

    public static Detection nothing() {
        return new Detection(List.of(), List.of());
    }

    public static Detection of(Signal signal) {
        return new Detection(List.of(signal), List.of());
    }

    public static Detection of(List<Signal> signals) {
        return new Detection(signals, List.of());
    }

    public boolean isEmpty() {
        return signals.isEmpty() && findings.isEmpty();
    }
}
