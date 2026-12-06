package br.dev.erick.scamradar.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.DetectorRunStatus;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DetectorRunnerTest {

    private static final AnalysisProperties FAST = new AnalysisProperties(
            Duration.ofMillis(200),
            Duration.ofMillis(400),
            90,
            Duration.ofMinutes(1),
            3,
            Duration.ofSeconds(5),
            Duration.ofMillis(600));

    private final AnalysisWorkers workers = new AnalysisWorkers();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final AnalysisMetrics metrics = new AnalysisMetrics(registry);

    @AfterEach
    void stopWorkers() {
        workers.close();
    }

    @Test
    void runsEveryApplicableDetectorAndKeepsGoingWhenOneFails() {
        var runner = new DetectorRunner(
                List.of(
                        detector("OK", evidence -> Detection.of(signal("OK"))),
                        detector("SLOW", evidence -> sleepThen(Duration.ofSeconds(2))),
                        detector("BROKEN", evidence -> {
                            throw new IllegalStateException("boom");
                        }),
                        new FakeDetector("NOT_FOR_THIS", false, false, evidence -> Detection.nothing())),
                FAST,
                workers,
                metrics);
        Map<String, DetectorRunStatus> delivered = new ConcurrentHashMap<>();

        var report = runner.run(Evidence.of("oi"), result -> delivered.put(result.detectorId(), result.status()));

        assertThat(delivered)
                .containsEntry("OK", DetectorRunStatus.OK)
                .containsEntry("SLOW", DetectorRunStatus.TIMEOUT)
                .containsEntry("BROKEN", DetectorRunStatus.ERROR)
                .doesNotContainKey("NOT_FOR_THIS");
        assertThat(report.applicable()).isEqualTo(3);
        assertThat(report.failed()).isEqualTo(2);
        assertThat(report.signals()).extracting(Signal::code).containsExactly("OK");
    }

    @Test
    void givesNetworkDetectorsMoreTime() {
        var runner = new DetectorRunner(
                List.of(new FakeDetector("RDAP", true, true, evidence -> sleepThen(Duration.ofMillis(300)))),
                FAST,
                workers,
                metrics);

        var report = runner.run(Evidence.of("x"), result -> {});

        assertThat(report.results()).extracting(DetectorResult::status).containsExactly(DetectorRunStatus.OK);
    }

    @Test
    void runsDetectorsInParallel() {
        var runner = new DetectorRunner(
                List.of(
                        detector("A", evidence -> sleepThen(Duration.ofMillis(150))),
                        detector("B", evidence -> sleepThen(Duration.ofMillis(150))),
                        detector("C", evidence -> sleepThen(Duration.ofMillis(150)))),
                FAST,
                workers,
                metrics);
        long started = System.nanoTime();

        runner.run(Evidence.of("x"), result -> {});

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofMillis(400));
    }

    @Test
    void leavesTheAiDetectorsOutOfTheQuickRun() {
        var runner = new DetectorRunner(
                List.of(
                        detector("QUICK", evidence -> Detection.of(signal("QUICK"))),
                        new AiDetector("AI_ON", true, evidence -> Detection.of(signal("AI_X"))),
                        new AiDetector("AI_OFF", false, evidence -> Detection.nothing())),
                FAST,
                workers,
                metrics);

        var report = runner.run(Evidence.of("oi"), result -> {});

        assertThat(report.results()).extracting(DetectorResult::detectorId).containsExactly("QUICK");
        assertThat(runner.aiDetectorsFor(Evidence.of("oi")))
                .extracting(SignalDetector::id)
                .containsExactly("AI_ON");
    }

    @Test
    void givesTheAiDetectorsTheirOwnLongerTimeout() {
        var slowAi = new AiDetector("AI_SLOW", true, evidence -> sleepThen(Duration.ofMillis(500)));
        var runner = new DetectorRunner(List.of(slowAi), FAST, workers, metrics);
        List<String> delivered = new java.util.concurrent.CopyOnWriteArrayList<>();

        var report = runner.runAi(List.of(slowAi), Evidence.of("oi"), result -> delivered.add(result.detectorId()));

        // 500 ms would be a timeout for any other detector (200 ms, or 400 ms with network)
        assertThat(report.results()).extracting(DetectorResult::status).containsExactly(DetectorRunStatus.OK);
        assertThat(delivered).containsExactly("AI_SLOW");
    }

    @Test
    void measuresEachRunByDetectorHowItEndedAndWhetherItFoundSomething() {
        var runner = new DetectorRunner(
                List.of(
                        detector("FOUND", evidence -> Detection.of(signal("FOUND"))),
                        detector("QUIET", evidence -> Detection.nothing()),
                        detector("SLOW", evidence -> sleepThen(Duration.ofSeconds(2))),
                        detector("BROKEN", evidence -> {
                            throw new IllegalStateException("boom");
                        })),
                FAST,
                workers,
                metrics);

        runner.run(Evidence.of("oi"), result -> {});
        runner.run(Evidence.of("oi de novo"), result -> {});

        assertThat(timer("FOUND", "ok", "true").count()).isEqualTo(2);
        assertThat(timer("QUIET", "ok", "false").count()).isEqualTo(2);
        assertThat(timer("SLOW", "timeout", "false").count()).isEqualTo(2);
        assertThat(timer("SLOW", "timeout", "false").max(TimeUnit.MILLISECONDS)).isGreaterThanOrEqualTo(200);
        assertThat(timer("BROKEN", "error", "false").count()).isEqualTo(2);
        assertThat(registry.find(AnalysisMetrics.DETECTOR_RUN).timers()).hasSize(4);
    }

    private Timer timer(String detector, String status, String found) {
        return registry.get(AnalysisMetrics.DETECTOR_RUN)
                .tags("detector", detector, "status", status, "found", found)
                .timer();
    }

    private static FakeDetector detector(String id, Function<Evidence, Detection> behavior) {
        return new FakeDetector(id, false, true, behavior);
    }

    private static Signal signal(String code) {
        return new Signal(code, Severity.LOW, 1.0, "t", "w", null, ScamType.GENERIC);
    }

    private static Detection sleepThen(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return Detection.nothing();
    }

    private record FakeDetector(
            String id, boolean requiresNetwork, boolean applies, Function<Evidence, Detection> behavior)
            implements SignalDetector {

        @Override
        public boolean supports(Evidence evidence) {
            return applies;
        }

        @Override
        public Detection detect(Evidence evidence) {
            return behavior.apply(evidence);
        }
    }

    private record AiDetector(String id, boolean applies, Function<Evidence, Detection> behavior)
            implements SignalDetector {

        @Override
        public boolean usesAi() {
            return true;
        }

        @Override
        public boolean supports(Evidence evidence) {
            return applies;
        }

        @Override
        public Detection detect(Evidence evidence) {
            return behavior.apply(evidence);
        }
    }
}
