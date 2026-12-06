package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.DetectorRunStatus;
import br.dev.erick.scamradar.analysis.model.DetectorSettings;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Runs every applicable detector in parallel on virtual threads, each with its own timeout (RF07). A detector that
 * throws or takes too long becomes "not checked"; the others carry on. Results are handed over as they arrive. The
 * detectors that ask the AI run apart, after the first verdict ({@link SignalDetector#usesAi()}).
 */
@Component
public class DetectorRunner {

    private static final Logger log = LoggerFactory.getLogger(DetectorRunner.class);

    private final List<SignalDetector> detectors;
    private final AnalysisProperties properties;
    private final AnalysisWorkers workers;
    private final AnalysisMetrics metrics;

    public DetectorRunner(
            List<SignalDetector> detectors,
            AnalysisProperties properties,
            AnalysisWorkers workers,
            AnalysisMetrics metrics) {
        this.detectors = List.copyOf(detectors);
        this.properties = properties;
        this.workers = workers;
        this.metrics = metrics;
    }

    /** The quick detectors: the first verdict waits for these only (RNF02). */
    public DetectorReport run(Evidence evidence, Consumer<DetectorResult> onResult) {
        return run(evidence, DetectorSettings.DEFAULTS, onResult);
    }

    /** The quick detectors the guardian left on (RF43); one switched off is not "not checked", it is not there. */
    public DetectorReport run(Evidence evidence, DetectorSettings settings, Consumer<DetectorResult> onResult) {
        return run(
                detectors.stream()
                        .filter(detector -> !detector.usesAi())
                        .filter(detector -> settings.enabled(detector.id()))
                        .filter(detector -> supports(detector, evidence))
                        .toList(),
                evidence,
                onResult);
    }

    /** The detectors that would send this evidence to the AI; none when the AI is off. */
    public List<SignalDetector> aiDetectorsFor(Evidence evidence) {
        return detectors.stream()
                .filter(SignalDetector::usesAi)
                .filter(detector -> supports(detector, evidence))
                .toList();
    }

    /** Runs the detectors {@link #aiDetectorsFor} found, each with the long AI timeout. */
    public DetectorReport runAi(
            List<SignalDetector> aiDetectors, Evidence evidence, Consumer<DetectorResult> onResult) {
        return run(aiDetectors, evidence, onResult);
    }

    public List<String> detectorIds() {
        return detectors.stream().map(SignalDetector::id).toList();
    }

    /** The ones the guardian switches and weighs: all but those that ask the AI, which the AI switch rules. */
    public List<String> configurableIds() {
        return detectors.stream()
                .filter(detector -> !detector.usesAi())
                .map(SignalDetector::id)
                .toList();
    }

    private DetectorReport run(List<SignalDetector> applicable, Evidence evidence, Consumer<DetectorResult> onResult) {
        List<CompletableFuture<DetectorResult>> running = applicable.stream()
                .map(detector -> start(detector, evidence, onResult))
                .toList();
        return new DetectorReport(running.stream().map(CompletableFuture::join).toList());
    }

    private Duration timeoutOf(SignalDetector detector) {
        if (detector.usesAi()) {
            return properties.aiDetectorTimeout();
        }
        return detector.requiresNetwork() ? properties.networkDetectorTimeout() : properties.detectorTimeout();
    }

    private CompletableFuture<DetectorResult> start(
            SignalDetector detector, Evidence evidence, Consumer<DetectorResult> onResult) {
        long started = System.nanoTime();
        Duration timeout = timeoutOf(detector);
        return CompletableFuture.supplyAsync(() -> detector.detect(evidence), workers.executor())
                .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .handle((detection, error) -> {
                    Duration took = Duration.ofNanos(System.nanoTime() - started);
                    DetectorResult result = result(detector, detection, error, took.toMillis());
                    metrics.detectorRun(result, took);
                    return result;
                })
                .whenComplete((result, ignored) -> deliver(onResult, result));
    }

    private static DetectorResult result(
            SignalDetector detector, @Nullable Detection detection, @Nullable Throwable error, long millis) {
        if (error == null) {
            return new DetectorResult(
                    detector.id(), DetectorRunStatus.OK, millis, detection == null ? Detection.nothing() : detection);
        }
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        if (cause instanceof TimeoutException) {
            log.warn("Detector {} timed out after {} ms", detector.id(), millis);
            return new DetectorResult(detector.id(), DetectorRunStatus.TIMEOUT, millis, Detection.nothing());
        }
        log.warn("Detector {} failed: {}", detector.id(), cause.getClass().getSimpleName());
        return new DetectorResult(detector.id(), DetectorRunStatus.ERROR, millis, Detection.nothing());
    }

    private static boolean supports(SignalDetector detector, Evidence evidence) {
        try {
            return detector.supports(evidence);
        } catch (RuntimeException e) {
            log.warn(
                    "Detector {} failed on supports(): {}",
                    detector.id(),
                    e.getClass().getSimpleName());
            return false;
        }
    }

    private static synchronized void deliver(Consumer<DetectorResult> onResult, @Nullable DetectorResult result) {
        if (result == null) {
            return;
        }
        try {
            onResult.accept(result);
        } catch (RuntimeException e) {
            log.warn(
                    "Could not record the result of {}: {}",
                    result.detectorId(),
                    e.getClass().getSimpleName());
        }
    }
}
