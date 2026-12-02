package br.dev.erick.scamradar.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.service.CombinationRuleEngine;
import br.dev.erick.scamradar.analysis.service.DetectorRunner;
import br.dev.erick.scamradar.analysis.service.RiskScoringPolicy;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.testing.Corpus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Runs the real detectors, rules and scoring over the labeled corpus (T2.13) and writes target/corpus-report.md.
 * Targets (T8.5): scam recall at least 90%, false positives at most 10%, and the right scam type for at least 85% of
 * the scams caught, since the type picks the "what to do" advice.
 */
@IntegrationTest
class CorpusBenchmarkTest {

    static final double MIN_RECALL = 0.90;
    static final double MAX_FALSE_POSITIVES = 0.10;
    static final double MIN_TYPE_ACCURACY = 0.85;

    @Autowired
    DetectorRunner runner;

    @Autowired
    CombinationRuleEngine rules;

    @Autowired
    RiskScoringPolicy scoring;

    @Test
    void meetsTheRecallAndFalsePositiveTargets() throws IOException {
        List<Outcome> outcomes = Corpus.messages().stream().map(this::evaluate).toList();

        long scams =
                outcomes.stream().filter(outcome -> outcome.message().scam()).count();
        long legitimate = outcomes.size() - scams;
        long caught = outcomes.stream()
                .filter(outcome -> outcome.message().scam() && outcome.flagged())
                .count();
        long falseAlarms = outcomes.stream()
                .filter(outcome -> !outcome.message().scam() && outcome.flagged())
                .count();
        List<Outcome> typed = outcomes.stream()
                .filter(outcome -> outcome.message().type() != null && outcome.flagged())
                .toList();
        var metrics = new Metrics(
                (double) caught / scams,
                (double) falseAlarms / legitimate,
                caught + falseAlarms == 0 ? 1 : (double) caught / (caught + falseAlarms),
                typed.isEmpty()
                        ? 1
                        : (double) typed.stream().filter(Outcome::rightType).count() / typed.size());

        writeReport(outcomes, metrics);

        assertThat(metrics.recall()).as("scam recall").isGreaterThanOrEqualTo(MIN_RECALL);
        assertThat(metrics.falsePositiveRate()).as("false positive rate").isLessThanOrEqualTo(MAX_FALSE_POSITIVES);
        assertThat(metrics.typeAccuracy()).as("right scam type").isGreaterThanOrEqualTo(MIN_TYPE_ACCURACY);
    }

    private Outcome evaluate(Corpus.Message message) {
        Evidence evidence = Evidence.of(message.text());
        DetectorReport report = runner.run(evidence, result -> {});
        List<Signal> signals = new ArrayList<>(report.signals());
        signals.addAll(rules.combine(signals));
        RiskAssessment assessment =
                scoring.assess(signals, Map.of(), !evidence.isEmpty(), report.applicable(), report.failed());
        return new Outcome(message, assessment, signals);
    }

    private static void writeReport(List<Outcome> outcomes, Metrics metrics) throws IOException {
        var report = new StringBuilder();
        report.append("# Corpus benchmark\n\n");
        report.append("| Recall (golpes pegos) | Falso positivo | Precisão | Tipo de golpe certo |\n");
        report.append("|---|---|---|---|\n");
        report.append(String.format(
                Locale.ROOT,
                "| %.1f%% | %.1f%% | %.1f%% | %.1f%% |%n%n",
                metrics.recall() * 100,
                metrics.falsePositiveRate() * 100,
                metrics.precision() * 100,
                metrics.typeAccuracy() * 100));
        report.append("| Rótulo | Veredito | Nota | Tipo | Sinais | Mensagem |\n|---|---|---|---|---|---|\n");
        for (Outcome outcome : outcomes) {
            String mark = outcome.message().scam() == outcome.flagged() ? "" : " ❌";
            report.append(String.format(
                    Locale.ROOT,
                    "| %s%s | %s | %d | %s | %s | %s |%n",
                    outcome.message().scam() ? "golpe" : "legítima",
                    mark,
                    outcome.assessment().verdict(),
                    outcome.assessment().score(),
                    outcome.typeCell(),
                    outcome.signals().stream().map(Signal::code).distinct().collect(Collectors.joining(", ")),
                    outcome.message().text().replace("|", "/")));
        }
        Path target = Path.of("target", "corpus-report.md");
        Files.createDirectories(target.getParent());
        Files.writeString(target, report);
    }

    private record Metrics(double recall, double falsePositiveRate, double precision, double typeAccuracy) {}

    private record Outcome(Corpus.Message message, RiskAssessment assessment, List<Signal> signals) {

        boolean flagged() {
            return assessment.verdict() == Verdict.SUSPICIOUS || assessment.verdict() == Verdict.LIKELY_SCAM;
        }

        boolean rightType() {
            return assessment.scamType().name().equals(message.type());
        }

        String typeCell() {
            String expected = message.type();
            if (expected == null || !flagged()) {
                return "";
            }
            return rightType() ? expected : expected + " → " + assessment.scamType() + " ❌";
        }
    }
}
