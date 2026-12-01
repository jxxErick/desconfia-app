package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** What a writer gets to explain: the text, the signals and the verdict already decided. */
public record ExplanationRequest(String text, List<Signal> signals, Verdict verdict, int score, ScamType scamType) {

    public ExplanationRequest {
        signals = List.copyOf(signals);
    }
}
