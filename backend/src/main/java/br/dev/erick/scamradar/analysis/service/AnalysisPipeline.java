package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.DetectorSettings;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Submission;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * extract -> quick detectors in parallel (each result goes live) -> combination rules -> first verdict -> detectors
 * that ask the AI, when it is on -> final verdict -> explanation (docs/02-design.md §4). Runs in the background; the
 * request that created the analysis already answered 202.
 */
@Component
public class AnalysisPipeline {

    private static final Logger log = LoggerFactory.getLogger(AnalysisPipeline.class);

    private final EvidenceBuilder evidenceBuilder;
    private final DetectorSettingsService detectorSettings;
    private final DetectorRunner runner;
    private final CombinationRuleEngine rules;
    private final RiskScoringPolicy scoring;
    private final ExplanationService explanations;
    private final AnalysisRecorder recorder;
    private final AnalysisEvents events;
    private final AnalysisWorkers workers;
    private final AnalysisMetrics metrics;

    public AnalysisPipeline(
            EvidenceBuilder evidenceBuilder,
            DetectorSettingsService detectorSettings,
            DetectorRunner runner,
            CombinationRuleEngine rules,
            RiskScoringPolicy scoring,
            ExplanationService explanations,
            AnalysisRecorder recorder,
            AnalysisEvents events,
            AnalysisWorkers workers,
            AnalysisMetrics metrics) {
        this.evidenceBuilder = evidenceBuilder;
        this.detectorSettings = detectorSettings;
        this.runner = runner;
        this.rules = rules;
        this.scoring = scoring;
        this.explanations = explanations;
        this.recorder = recorder;
        this.events = events;
        this.workers = workers;
        this.metrics = metrics;
    }

    public void start(UUID id, Submission submission) {
        workers.executor().submit(() -> run(id, submission));
    }

    void run(UUID id, Submission submission) {
        long started = System.nanoTime();
        try {
            Evidence evidence = evidenceBuilder.build(submission);
            recorder.recordText(id, evidence.text());
            Consumer<DetectorResult> live = result -> {
                recorder.recordResult(id, result);
                events.publish(id, AnalysisEvents.SIGNAL);
            };
            DetectorSettings settings = detectorSettings.current();
            DetectorReport report = runner.run(evidence, settings, live);
            Map<String, Double> weights = settings.signalWeights(report);
            List<Signal> signals = new ArrayList<>(report.signals());
            List<Signal> combined = rules.combine(signals);
            recorder.recordRuleSignals(id, combined);
            signals.addAll(combined);
            RiskAssessment assessment = showVerdict(id, evidence, signals, weights, report);
            metrics.firstVerdict(
                    Duration.ofNanos(System.nanoTime() - started),
                    !submission.files().isEmpty());

            List<SignalDetector> ai = runner.aiDetectorsFor(evidence);
            if (!ai.isEmpty()) {
                recorder.markAiUsed(id);
                events.publish(id, AnalysisEvents.SIGNAL);
                signals.addAll(runner.runAi(ai, evidence, live).signals());
                // the AI only adds signals, so this verdict is never lower than the first one
                assessment = showVerdict(id, evidence, signals, weights, report);
            }
            Explanation explanation = explanations.best(request(evidence, signals, assessment));
            recorder.complete(id, assessment, explanation);
            events.publish(id, AnalysisEvents.EXPLANATION);
        } catch (RuntimeException e) {
            log.error("Analysis {} failed", id, e);
            recorder.fail(id);
        } finally {
            events.finish(id);
        }
    }

    /**
     * Scores the signals so far and shows the verdict with the text template right away. Only the quick detectors
     * count as "not checked": an AI that fails or is slow never makes the verdict inconclusive.
     */
    private RiskAssessment showVerdict(
            UUID id, Evidence evidence, List<Signal> signals, Map<String, Double> weights, DetectorReport quick) {
        RiskAssessment assessment =
                scoring.assess(signals, weights, !evidence.isEmpty(), quick.applicable(), quick.failed());
        recorder.recordVerdict(id, assessment, explanations.fallback(request(evidence, signals, assessment)));
        events.publish(id, AnalysisEvents.VERDICT);
        return assessment;
    }

    private static ExplanationRequest request(Evidence evidence, List<Signal> signals, RiskAssessment assessment) {
        return new ExplanationRequest(
                evidence.text(), signals, assessment.verdict(), assessment.score(), assessment.scamType());
    }
}
