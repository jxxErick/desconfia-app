package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.message.model.MessagePattern;
import br.dev.erick.scamradar.message.model.MessagePatterns;
import br.dev.erick.scamradar.shared.text.TextNormalizer;

/** A detector whose rule is one entry of message-patterns.yml; subclasses only say which entry. */
abstract class PatternDetector implements SignalDetector {

    private final MessagePattern pattern;

    PatternDetector(MessagePatterns patterns, String code) {
        this.pattern = patterns.get(code);
    }

    @Override
    public final String id() {
        return pattern.code();
    }

    @Override
    public final boolean supports(Evidence evidence) {
        return evidence.hasText();
    }

    @Override
    public final Detection detect(Evidence evidence) {
        return pattern.findIn(TextNormalizer.normalizeWithOffsets(evidence.text()))
                .map(Detection::of)
                .orElseGet(Detection::nothing);
    }
}
