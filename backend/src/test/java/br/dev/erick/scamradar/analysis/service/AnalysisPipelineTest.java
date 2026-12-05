package br.dev.erick.scamradar.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/** The two phases: the verdict of the quick checks shows at once, the AI comes after and can only raise it. */
class AnalysisPipelineTest {

    private static final String TEXT = "Tô precisando de um Pix urgente hoje";
    private static final AnalysisProperties PROPERTIES = new AnalysisProperties(
            Duration.ofSeconds(1),
            Duration.ofSeconds(2),
            90,
            Duration.ofMinutes(1),
            3,
            Duration.ofSeconds(5),
            Duration.ofSeconds(5));

    private final UUID id = UUID.randomUUID();
    private final AnalysisWorkers workers = new AnalysisWorkers();
    private final AnalysisRecorder recorder = mock(AnalysisRecorder.class);
    private final AnalysisEvents events = mock(AnalysisEvents.class);

    // MEDIUM x 0.8 = 0.28 -> score 28, "Suspeito"
    private final SignalDetector urgency = detector(false, true, evidence -> Detection.of(signal("MSG_URGENCY")));

    @AfterEach
    void stopWorkers() {
        workers.close();
    }

    @Test
    void showsTheFirstVerdictBeforeTheAiAndTheAiOnlyRaisesIt() {
        // HIGH x 0.9 = 0.54, capped at 0.5: 1 - 0.72 x 0.5 = 0.64
        var ai = detector(true, true, evidence -> Detection.of(signal("AI_MONEY_REQUEST", Severity.HIGH, 0.9)));

        pipeline(urgency, ai).run(id, Submission.text(TEXT));

        InOrder order = inOrder(recorder, events);
        order.verify(recorder).recordVerdict(eq(id), argThat(scored(28, Verdict.SUSPICIOUS)), any());
        order.verify(events).publish(id, AnalysisEvents.VERDICT);
        order.verify(recorder).markAiUsed(id);
        order.verify(recorder)
                .recordResult(eq(id), argThat(result -> result.detectorId().equals("AI")));
        order.verify(recorder).recordVerdict(eq(id), argThat(scored(64, Verdict.LIKELY_SCAM)), any());
        order.verify(recorder).complete(eq(id), argThat(scored(64, Verdict.LIKELY_SCAM)), any());
        order.verify(events).publish(id, AnalysisEvents.EXPLANATION);
        order.verify(events).finish(id);
    }

    @Test
    void withTheAiOffTheFirstVerdictIsTheFinalOne() {
        var off = detector(true, false, evidence -> Detection.of(signal("AI_MONEY_REQUEST", Severity.HIGH, 0.9)));

        pipeline(urgency, off).run(id, Submission.text(TEXT));

        verify(recorder, never()).markAiUsed(any());
        verify(recorder, times(1)).recordVerdict(eq(id), any(), any());
        verify(recorder).complete(eq(id), argThat(scored(28, Verdict.SUSPICIOUS)), any());
    }

    @Test
    void anAiThatFailsLeavesTheFirstVerdictAndTheTemplate() {
        var broken = detector(true, true, evidence -> {
            throw new IllegalStateException("A IA demorou mais de 60 s para responder.");
        });

        pipeline(urgency, broken).run(id, Submission.text(TEXT));

        ArgumentCaptor<Explanation> explanation = ArgumentCaptor.forClass(Explanation.class);
        // one failed check of two is "not checked", but only the quick ones count for "inconclusive"
        verify(recorder).complete(eq(id), argThat(scored(28, Verdict.SUSPICIOUS)), explanation.capture());
        assertThat(explanation.getValue().writtenByAi()).isFalse();
        verify(recorder).markAiUsed(id);
    }

    private AnalysisPipeline pipeline(SignalDetector... detectors) {
        EvidenceBuilder builder = mock(EvidenceBuilder.class);
        when(builder.build(any())).thenReturn(Evidence.of(TEXT));
        return new AnalysisPipeline(
                builder,
                new DetectorRunner(List.of(detectors), PROPERTIES, workers),
                new CombinationRuleEngine(List.of()),
                new NoisyOrScoringPolicy(),
                new ExplanationService(List.of(new TemplateExplanationWriter())),
                recorder,
                events,
                workers);
    }

    private static org.mockito.ArgumentMatcher<RiskAssessment> scored(int score, Verdict verdict) {
        return assessment -> assessment != null && assessment.score() == score && assessment.verdict() == verdict;
    }

    private static Signal signal(String code) {
        return signal(code, Severity.MEDIUM, 0.8);
    }

    private static Signal signal(String code, Severity severity, double confidence) {
        return new Signal(code, severity, confidence, "t", "w", new Span(0, 3), ScamType.GENERIC);
    }

    private static SignalDetector detector(boolean usesAi, boolean applies, Function<Evidence, Detection> behavior) {
        return new SignalDetector() {
            @Override
            public String id() {
                return usesAi ? "AI" : "QUICK";
            }

            @Override
            public boolean usesAi() {
                return usesAi;
            }

            @Override
            public boolean supports(Evidence evidence) {
                return applies;
            }

            @Override
            public Detection detect(Evidence evidence) {
                return behavior.apply(evidence);
            }
        };
    }
}
