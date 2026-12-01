package br.dev.erick.scamradar.analysis.spi;

import java.util.Optional;

/** Writes the explanation; the highest priority writer that answers wins (AI first, templates as plan B). */
public interface ExplanationWriter {

    int priority();

    Optional<Explanation> write(ExplanationRequest request);
}
