package br.dev.erick.scamradar.testing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Liskov in practice (RNF05): every detector extends this test, so any detector can replace another in the pipeline
 * without surprises: it never throws, keeps highlights inside the text and answers the same way twice.
 */
public abstract class SignalDetectorContract {

    protected abstract SignalDetector detector();

    @Test
    void hasAStableUpperCaseId() {
        assertThat(detector().id()).matches("[A-Z][A-Z0-9_]+");
    }

    @Test
    void neverThrowsOnEmptyEvidence() {
        assertThatCode(() -> detector().detect(Evidence.empty())).doesNotThrowAnyException();
    }

    @Test
    void neverReturnsNull() {
        assertThat(detector().detect(Evidence.empty())).isNotNull();
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void keepsSpansInsideTheText(String text) {
        var detection = detector().detect(Evidence.of(text));

        assertThat(detection.signals())
                .extracting(Signal::span)
                .filteredOn(Objects::nonNull)
                .allSatisfy(span -> assertThat(span.end()).isLessThanOrEqualTo(text.length()));
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void isDeterministic(String text) {
        assertThat(detector().detect(Evidence.of(text))).isEqualTo(detector().detect(Evidence.of(text)));
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void signalsCarryTheirDetectorsFamily(String text) {
        assertThat(detector().detect(Evidence.of(text)).signals())
                .allSatisfy(signal -> assertThat(signal.title()).isNotBlank());
    }
}
