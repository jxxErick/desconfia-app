package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.message.model.MessagePatterns;
import java.util.List;
import java.util.Objects;

/** Helpers shared by the message detector tests. */
final class Detectors {

    static final MessagePatterns PATTERNS = MessagePatterns.load();

    private Detectors() {}

    static List<Signal> signals(SignalDetector detector, String text) {
        return detector.detect(Evidence.of(text)).signals();
    }

    static boolean fires(SignalDetector detector, String text) {
        return !signals(detector, text).isEmpty();
    }

    /** The highlighted part of the text, as the user will see it. */
    static String highlighted(SignalDetector detector, String text) {
        Span span = Objects.requireNonNull(signals(detector, text).getFirst().span());
        return text.substring(span.start(), span.end());
    }
}
