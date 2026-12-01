package br.dev.erick.scamradar.analysis.spi;

import org.jspecify.annotations.Nullable;

/**
 * What a detector found.
 *
 * @param code stable id, e.g. MSG_NEW_NUMBER
 * @param confidence 0 to 1
 * @param title short pt-BR text shown on the card
 * @param why plain-language reason (pt-BR)
 * @param span where it is in the text, when it comes from the text
 * @param subject what the signal is about, when there is one (a brand, a domain), used by combination rules
 */
public record Signal(
        String code,
        Severity severity,
        double confidence,
        String title,
        String why,
        @Nullable Span span,
        ScamType scamType,
        @Nullable String subject) {

    public Signal {
        if (confidence < 0 || confidence > 1) {
            throw new IllegalArgumentException("confidence must be between 0 and 1");
        }
    }

    public Signal(
            String code,
            Severity severity,
            double confidence,
            String title,
            String why,
            @Nullable Span span,
            ScamType scamType) {
        this(code, severity, confidence, title, why, span, scamType, null);
    }
}
