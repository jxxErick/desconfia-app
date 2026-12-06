package br.dev.erick.scamradar.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.ExplanationWriter;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Evidence building, explanations, live events and the failure path of the pipeline. */
class PipelinePartsTest {

    private static ExplanationRequest request(Verdict verdict, ScamType type) {
        var signal = new Signal("MSG_NEW_NUMBER", Severity.HIGH, 0.9, "t", "Porque sim.", null, type);
        return new ExplanationRequest("texto", List.of(signal), verdict, 50, type);
    }

    @Nested
    class Evidence {

        private static final AnalysisProperties QUICK_EXTRACTION = new AnalysisProperties(
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                90,
                Duration.ofMinutes(1),
                3,
                Duration.ofMillis(300),
                Duration.ofSeconds(5));

        private final AnalysisWorkers workers = new AnalysisWorkers();

        @AfterEach
        void stopWorkers() {
            workers.close();
        }

        @Test
        void joinsTheTextAndCodesOfEveryExtractorThatApplies() {
            var builder = builder(
                    extractor(true, new Extraction("texto colado", List.of())),
                    extractor(
                            true, new Extraction("texto do print", List.of(new DecodedCode(CodeFormat.QR_CODE, "x")))),
                    extractor(false, new Extraction("ignorado", List.of())));

            var evidence = builder.build(Submission.text("qualquer"));

            assertThat(evidence.text()).isEqualTo("texto colado\n\ntexto do print");
            assertThat(evidence.codes()).hasSize(1);
        }

        @Test
        void marksTheTextReadByOcr() {
            var builder = builder(
                    extractor(true, Extraction.text("olha isso")), extractor(true, Extraction.ocr(" Pague hoje ")));

            var evidence = builder.build(Submission.text("x"));

            assertThat(evidence.text()).isEqualTo("olha isso\n\nPague hoje");
            assertThat(evidence.ocrSpans()).containsExactly(new Span(11, 21));
            assertThat(evidence.readByOcr(new Span(11, 16))).isTrue();
            assertThat(evidence.readByOcr(new Span(5, 12))).isTrue();
            assertThat(evidence.readByOcr(new Span(0, 9))).isFalse();
        }

        @Test
        void aBrokenExtractorDoesNotStopTheOthers() {
            ContentExtractor broken = new ContentExtractor() {
                @Override
                public boolean supports(Submission submission) {
                    return true;
                }

                @Override
                public Extraction extract(Submission submission) {
                    throw new IllegalStateException("corrupted image");
                }
            };
            var builder = builder(broken, extractor(true, Extraction.text("ok")));

            assertThat(builder.build(Submission.text("x")).text()).isEqualTo("ok");
        }

        @Test
        void anExtractorThatHangsIsLeftBehind() {
            ContentExtractor stuck = new ContentExtractor() {
                @Override
                public boolean supports(Submission submission) {
                    return true;
                }

                @Override
                public Extraction extract(Submission submission) {
                    try {
                        Thread.sleep(Duration.ofSeconds(10));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return Extraction.text("tarde demais");
                }
            };
            var builder = builder(extractor(true, Extraction.text("a tempo")), stuck);

            long started = System.nanoTime();
            var evidence = builder.build(Submission.text("x"));

            assertThat(evidence.text()).isEqualTo("a tempo");
            assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(5));
        }

        private EvidenceBuilder builder(ContentExtractor... extractors) {
            return new EvidenceBuilder(List.of(extractors), QUICK_EXTRACTION, workers);
        }

        private ContentExtractor extractor(boolean applies, Extraction extraction) {
            return new ContentExtractor() {
                @Override
                public boolean supports(Submission submission) {
                    return applies;
                }

                @Override
                public Extraction extract(Submission submission) {
                    return extraction;
                }
            };
        }
    }

    @Nested
    class Explanations {

        @ParameterizedTest
        @EnumSource(Verdict.class)
        void theTemplateExplainsEveryVerdict(Verdict verdict) {
            var explanation = new TemplateExplanationWriter()
                    .write(request(verdict, ScamType.FAKE_RELATIVE))
                    .orElseThrow();

            assertThat(explanation.summary()).isNotBlank();
            assertThat(explanation.whatToDo()).isNotEmpty();
            assertThat(explanation.writtenByAi()).isFalse();
        }

        @Test
        void likelyScamNamesTheScamAndTheReason() {
            var explanation = new TemplateExplanationWriter()
                    .write(request(Verdict.LIKELY_SCAM, ScamType.FAKE_RELATIVE))
                    .orElseThrow();

            assertThat(explanation.summary()).contains("golpe do falso parente").contains("Porque sim.");
        }

        @Test
        void prefersTheHigherPriorityWriterAndFallsBackWhenItFails() {
            ExplanationWriter ai = writer(10, () -> Optional.of(new Explanation("da IA", List.of("x"), true)));
            ExplanationWriter broken = writer(20, () -> {
                throw new IllegalStateException("offline");
            });
            var service = new ExplanationService(List.of(new TemplateExplanationWriter(), ai, broken));

            assertThat(service.best(request(Verdict.SUSPICIOUS, ScamType.PHISHING))
                            .summary())
                    .isEqualTo("da IA");
            assertThat(service.hasBetterThanTemplate()).isTrue();
        }

        @Test
        void usesTheTemplateWhenNoWriterAnswers() {
            var service = new ExplanationService(List.of(writer(5, Optional::empty)));

            assertThat(service.best(request(Verdict.SUSPICIOUS, ScamType.PHISHING))
                            .writtenByAi())
                    .isFalse();
            assertThat(service.hasBetterThanTemplate()).isTrue();
            assertThat(new ExplanationService(List.of()).hasBetterThanTemplate())
                    .isFalse();
        }

        private ExplanationWriter writer(int priority, java.util.function.Supplier<Optional<Explanation>> answer) {
            return new ExplanationWriter() {
                @Override
                public int priority() {
                    return priority;
                }

                @Override
                public Optional<Explanation> write(ExplanationRequest request) {
                    return answer.get();
                }
            };
        }
    }

    @Nested
    class LiveEvents {

        private final AnalysisReader reader = mock(AnalysisReader.class);
        private final AnalysisEvents events = new AnalysisEvents(
                reader,
                new AnalysisProperties(
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(2),
                        90,
                        Duration.ofMinutes(1),
                        3,
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(5)));

        @Test
        void keepsListenersUntilTheAnalysisFinishes() {
            UUID id = UUID.randomUUID();
            when(reader.response(id)).thenReturn(Optional.of(response(id)));
            when(reader.isFinished(id)).thenReturn(false);

            events.subscribe(id);
            events.publish(id, AnalysisEvents.SIGNAL);

            assertThat(events.listenersOf(id)).isEqualTo(1);

            events.finish(id);

            assertThat(events.listenersOf(id)).isZero();
        }

        @Test
        void closesRightAwayWhenTheAnalysisIsAlreadyDone() {
            UUID id = UUID.randomUUID();
            when(reader.response(id)).thenReturn(Optional.of(response(id)));
            when(reader.isFinished(id)).thenReturn(true);

            events.subscribe(id);

            verify(reader).isFinished(id);
        }

        @Test
        void publishingWithoutListenersReadsNothing() {
            UUID id = UUID.randomUUID();

            events.publish(id, AnalysisEvents.SIGNAL);

            verify(reader, never()).response(any());
        }

        private AnalysisResponse response(UUID id) {
            return new AnalysisResponse(
                    id,
                    "RUNNING",
                    "PASTE",
                    "Mãe",
                    "texto",
                    List.of(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    List.of(),
                    false,
                    List.of(),
                    List.of(),
                    0,
                    Instant.parse("2026-12-01T15:00:00Z"),
                    null,
                    null);
        }
    }

    @Nested
    class Failure {

        @Test
        void aCrashMarksTheAnalysisAsFailedAndClosesTheStream() {
            UUID id = UUID.randomUUID();
            EvidenceBuilder builder = mock(EvidenceBuilder.class);
            when(builder.build(any())).thenThrow(new IllegalStateException("boom"));
            AnalysisRecorder recorder = mock(AnalysisRecorder.class);
            AnalysisEvents events = mock(AnalysisEvents.class);
            var pipeline = new AnalysisPipeline(
                    builder,
                    mock(DetectorSettingsService.class),
                    mock(DetectorRunner.class),
                    new CombinationRuleEngine(List.of()),
                    new NoisyOrScoringPolicy(),
                    new ExplanationService(List.of()),
                    recorder,
                    events,
                    new AnalysisWorkers(),
                    new AnalysisMetrics(new SimpleMeterRegistry()));

            pipeline.run(id, Submission.text("x"));

            verify(recorder).fail(id);
            verify(events).finish(id);
        }
    }
}
