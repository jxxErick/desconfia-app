package br.dev.erick.scamradar.analysis.dto;

import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import org.jspecify.annotations.Nullable;

/** A signal as the front draws it: a card, and a highlight when it has a place in the text. */
public record SignalResponse(
        String code,
        String severity,
        double confidence,
        String title,
        String why,
        @Nullable Integer start,
        @Nullable Integer end,
        String scamType) {

    public static SignalResponse of(Signal signal) {
        Span span = signal.span();
        return new SignalResponse(
                signal.code(),
                signal.severity().name(),
                signal.confidence(),
                signal.title(),
                signal.why(),
                span == null ? null : span.start(),
                span == null ? null : span.end(),
                signal.scamType().name());
    }
}
