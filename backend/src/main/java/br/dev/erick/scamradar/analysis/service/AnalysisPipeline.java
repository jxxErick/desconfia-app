package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Submission;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * extract -> detectors in parallel (each result goes live) -> combination rules -> score and verdict -> explanation
 * (docs/02-design.md §4). Runs in the background; the request that created the analysis already answered 202.
 */
@Component
public class AnalysisPipeline {

    private static final Logger log = LoggerFactory.getLogger(AnalysisPipeline.class);

    private final EvidenceBuilder evidenceBuilder;
    private final DetectorRunner runner;
    private final CombinationRuleEngine rules;
    private final RiskScoringPolicy scoring;
    private final ExplanationService explanations;
    private final AnalysisRecorder recorder;
    private final AnalysisEvents events;
    private final AnalysisWorkers workers;

    public AnalysisPipeline(
            EvidenceBuilder evidenceBuilder,
            DetectorRunner runner,
            CombinationRuleEngine rules,
            RiskScoringPolicy scoring,
            ExplanationService explanations,
            AnalysisRecorder recorder,
            AnalysisEvents events,
            AnalysisWorkers workers) {
        this.evidenceBuilder = evidenceBuilder;
        this.runner = runner;
        this.rules = rules;
        this.scoring = scoring;
        this.explanations = explanations;
        this.recorder = recorder;
        this.events = events;
        this.workers = workers;
    }

    public void start(UUID id, Submission submission) {
        workers.executor().submit(() -> run(id, submission));
    }

    void run(UUID id, Submission submission) {
        try {
            Evidence evidence = evidenceBuilder.build(submission);
            recorder.recordText(id, evidence.text());
            DetectorReport report = runner.run(evidence, result -> {
                recorder.recordResult(id, result);
                events.publish(id, AnalysisEvents.SIGNAL);
            });
            List<Signal> signals = new ArrayList<>(report.signals());
            List<Signal> combined = rules.combine(signals);
            recorder.recordRuleSignals(id, combined);
            signals.addAll(combined);

            RiskAssessment assessment =
                    scoring.assess(signals, Map.of(), !evidence.isEmpty(), report.applicable(), report.failed());
            var request = new ExplanationRequest(
                    evidence.text(), signals, assessment.verdict(), assessment.score(), assessment.scamType());
            Explanation explanation = explanations.best(request);
            recorder.complete(id, assessment, explanation);
            events.publish(id, AnalysisEvents.VERDICT);
        } catch (RuntimeException e) {
            log.error("Analysis {} failed", id, e);
            recorder.fail(id);
        } finally {
            events.finish(id);
        }
    }
}
