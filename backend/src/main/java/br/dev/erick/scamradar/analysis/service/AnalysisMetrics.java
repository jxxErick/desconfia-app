package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.DetectorResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * What the analyses measure (RNF08), at /api/actuator/metrics for guardians: how long each detector takes, how it
 * ended and whether it found something; and how long the first verdict takes, the one the screen waits for (RNF02:
 * under 3 s at p95 for text). Tags carry detector ids and outcomes only, never content.
 */
@Component
public class AnalysisMetrics {

    static final String DETECTOR_RUN = "scamradar.detector.run";
    static final String FIRST_VERDICT = "scamradar.analysis.first.verdict";

    private final MeterRegistry registry;

    public AnalysisMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    /** Tags: detector (its id), status (ok, error or timeout) and found (true when it raised a signal). */
    public void detectorRun(DetectorResult result, Duration took) {
        Timer.builder(DETECTOR_RUN)
                .description("One detector on one analysis")
                .tag("detector", result.detectorId())
                .tag("status", result.status().name().toLowerCase(Locale.ROOT))
                .tag("found", Boolean.toString(!result.detection().signals().isEmpty()))
                .register(registry)
                .record(took);
    }

    /** Tag input: text, or files when prints or PDFs came along (reading them takes longer). */
    public void firstVerdict(Duration took, boolean withFiles) {
        Timer.builder(FIRST_VERDICT)
                .description("From the start of an analysis to its first verdict, before the AI")
                .tag("input", withFiles ? "files" : "text")
                .publishPercentiles(0.5, 0.95)
                .register(registry)
                .record(took);
    }
}
