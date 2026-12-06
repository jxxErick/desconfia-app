package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.AnalysisCompleted;
import br.dev.erick.scamradar.analysis.AnalysisPurged;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.repository.AnalysisRepository;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Every write of the pipeline, each in its own short transaction so the live screen sees progress. */
@Component
public class AnalysisRecorder {

    static final String RULES = "RULES";

    private final AnalysisRepository repository;
    private final ApplicationEventPublisher events;
    private final JsonMapper json;
    private final Clock clock;

    public AnalysisRecorder(
            AnalysisRepository repository, ApplicationEventPublisher events, JsonMapper json, Clock clock) {
        this.repository = repository;
        this.events = events;
        this.json = json;
        this.clock = clock;
    }

    @Transactional
    public void create(Analysis analysis) {
        repository.save(analysis);
    }

    @Transactional
    public void recordText(UUID id, String evidenceText) {
        find(id).recordText(evidenceText);
    }

    @Transactional
    public void recordResult(UUID id, DetectorResult result) {
        Analysis analysis = find(id);
        analysis.addRun(result.detectorId(), result.status(), result.millis());
        result.detection().signals().forEach(signal -> analysis.addSignal(result.detectorId(), signal));
        result.detection()
                .findings()
                .forEach(finding -> analysis.addFinding(finding.kind(), json.writeValueAsString(finding)));
    }

    @Transactional
    public void recordRuleSignals(UUID id, List<Signal> signals) {
        Analysis analysis = find(id);
        signals.forEach(signal -> analysis.addSignal(RULES, signal));
    }

    /** The verdict so far, shown while the AI still reads; the analysis keeps running. */
    @Transactional
    public void recordVerdict(UUID id, RiskAssessment assessment, Explanation explanation) {
        find(id).updateVerdict(assessment, explanation);
    }

    /** Before the text goes to the AI, so the screen can say it (RF30). */
    @Transactional
    public void markAiUsed(UUID id) {
        find(id).markAiUsed();
    }

    /** Final verdict and explanation; other modules hear about it after the commit. */
    @Transactional
    public void complete(UUID id, RiskAssessment assessment, Explanation explanation) {
        Analysis analysis = find(id);
        analysis.complete(assessment, explanation, clock.instant());
        events.publishEvent(new AnalysisCompleted(
                analysis.id(), analysis.userId(), assessment.verdict(), assessment.score(), assessment.scamType()));
    }

    @Transactional
    public void fail(UUID id) {
        repository.findById(id).ifPresent(analysis -> analysis.fail(clock.instant()));
    }

    @Transactional
    public void delete(UUID id) {
        repository.deleteById(id);
    }

    /** Retention (RF44), once the files left the disk; other modules hear about it after the commit. */
    @Transactional
    public void purge(UUID id) {
        repository.findById(id).filter(analysis -> !analysis.purged()).ifPresent(analysis -> {
            analysis.purgeContent(clock.instant());
            events.publishEvent(new AnalysisPurged(id));
        });
    }

    private Analysis find(UUID id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("a análise"));
    }
}
