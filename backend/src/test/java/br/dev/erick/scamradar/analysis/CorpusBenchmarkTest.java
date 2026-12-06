package br.dev.erick.scamradar.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.analysis.model.CombinationRules;
import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.service.CombinationRuleEngine;
import br.dev.erick.scamradar.analysis.service.DetectorRunner;
import br.dev.erick.scamradar.analysis.service.DetectorSettingsService;
import br.dev.erick.scamradar.analysis.service.RiskScoringPolicy;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.testing.Corpus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Runs the real detectors, rules and scoring over the labeled corpus (T2.13) and writes target/corpus-report.md, which
 * CI puts on the run's page. Targets (T8.5): scam recall at least 90%, false positives at most 10%, and the right scam
 * type for at least 85% of the scams caught, since the type picks the "what to do" advice.
 */
@IntegrationTest
class CorpusBenchmarkTest {

    static final double MIN_RECALL = 0.90;
    static final double MAX_FALSE_POSITIVES = 0.10;
    static final double MIN_TYPE_ACCURACY = 0.85;

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final Map<String, String> GROUPS =
            Map.of("MESSAGE", "Mensagem", "LINK", "Link", "PAYMENT", "Boleto e Pix");

    @Autowired
    DetectorRunner runner;

    @Autowired
    CombinationRuleEngine rules;

    @Autowired
    RiskScoringPolicy scoring;

    @Autowired
    DetectorSettingsService detectors;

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

        writeReport(outcomes, metrics, checks());

        assertThat(metrics.recall()).as("scam recall").isGreaterThanOrEqualTo(MIN_RECALL);
        assertThat(metrics.falsePositiveRate()).as("false positive rate").isLessThanOrEqualTo(MAX_FALSE_POSITIVES);
        assertThat(metrics.typeAccuracy()).as("right scam type").isGreaterThanOrEqualTo(MIN_TYPE_ACCURACY);
    }

    private Outcome evaluate(Corpus.Message message) {
        Evidence evidence = Evidence.of(message.text());
        DetectorReport report = runner.run(evidence, result -> {});
        List<Signal> combined = rules.combine(report.signals());
        List<Signal> signals = new ArrayList<>(report.signals());
        signals.addAll(combined);
        RiskAssessment assessment =
                scoring.assess(signals, Map.of(), !evidence.isEmpty(), report.applicable(), report.failed());
        Map<String, Severity> fired = new HashMap<>();
        for (DetectorResult result : report.results()) {
            result.detection()
                    .signals()
                    .forEach(signal ->
                            fired.merge(result.detectorId(), signal.severity(), CorpusBenchmarkTest::stronger));
        }
        combined.forEach(signal -> fired.merge(signal.code(), signal.severity(), CorpusBenchmarkTest::stronger));
        return new Outcome(
                message,
                assessment,
                signals,
                ids(report, result -> true),
                fired,
                ids(report, DetectorResult::notChecked));
    }

    private static Severity stronger(Severity one, Severity other) {
        return one.compareTo(other) >= 0 ? one : other;
    }

    private static Set<String> ids(DetectorReport report, Predicate<DetectorResult> filter) {
        return report.results().stream()
                .filter(filter)
                .map(DetectorResult::detectorId)
                .collect(Collectors.toSet());
    }

    /** Every detector the guardian can switch, in the order of the settings page, then every combination rule. */
    private List<Check> checks() {
        Stream<Check> fromDetectors = detectors.list().stream()
                .map(detector -> new Check(
                        detector.id(),
                        detector.title(),
                        GROUPS.getOrDefault(detector.group(), detector.group()),
                        false));
        Stream<Check> fromRules = CombinationRules.load().stream()
                .map(rule -> new Check(rule.id(), rule.title().replace("{brand}", "X"), "Regra", true));
        return Stream.concat(fromDetectors, fromRules).toList();
    }

    private static void writeReport(List<Outcome> outcomes, Metrics metrics, List<Check> checks) throws IOException {
        long scams =
                outcomes.stream().filter(outcome -> outcome.message().scam()).count();
        var report = new StringBuilder();
        report.append("# Benchmark do corpus\n\n");
        report.append(String.format(
                PT_BR,
                "%d mensagens sintéticas e rotuladas (%d golpes e %d legítimas), com todos os detectores ligados,"
                        + " peso 1 e sem a IA. Alerta = veredito SUSPICIOUS ou LIKELY_SCAM.\n\n",
                outcomes.size(),
                scams,
                outcomes.size() - scams));
        report.append("| Medida | Resultado | Meta |\n|---|---|---|\n");
        report.append(String.format(
                PT_BR,
                "| Recall: golpes com alerta | %.1f%% %s | ≥ %.0f%% |\n",
                metrics.recall() * 100,
                met(metrics.recall() >= MIN_RECALL),
                MIN_RECALL * 100));
        report.append(String.format(
                PT_BR,
                "| Falso positivo: legítimas com alerta | %.1f%% %s | ≤ %.0f%% |\n",
                metrics.falsePositiveRate() * 100,
                met(metrics.falsePositiveRate() <= MAX_FALSE_POSITIVES),
                MAX_FALSE_POSITIVES * 100));
        report.append(
                String.format(PT_BR, "| Precisão: alertas que eram golpe | %.1f%% | |\n", metrics.precision() * 100));
        report.append(String.format(
                PT_BR,
                "| Tipo de golpe certo, nos golpes com alerta | %.1f%% %s | ≥ %.0f%% |\n\n",
                metrics.typeAccuracy() * 100,
                met(metrics.typeAccuracy() >= MIN_TYPE_ACCURACY),
                MIN_TYPE_ACCURACY * 100));

        report.append("## Erros\n\n");
        List<Outcome> wrong =
                outcomes.stream().filter(outcome -> !outcome.right()).toList();
        if (wrong.isEmpty()) {
            report.append("Nenhum: todo golpe teve alerta, com o tipo certo, e nenhuma legítima teve.\n\n");
        } else {
            messageTable(report, wrong);
            report.append('\n');
        }

        report.append("## Por detector\n\n");
        report.append("Rodou: em quantas mensagens o detector se aplicou (as regras olham todas). Golpes e Legítimas:"
                + " em quantas achou algo; nas legítimas é alarme falso dele, mesmo quando a nota final não chegou a"
                + " alerta. Precisão: dos achados, quantos em golpe; \"só informa\" quando o sinal não pesa na nota,"
                + " como o de boleto vencido. Falhou: erro ou tempo esgotado.\n\n");
        report.append("| Detector | Grupo | Rodou | Golpes | Legítimas | Precisão | Falhou |\n");
        report.append("|---|---|---|---|---|---|---|\n");
        for (Check check : checks) {
            long ran = check.rule()
                    ? outcomes.size()
                    : count(outcomes, outcome -> outcome.ran().contains(check.id()));
            long inScams = count(
                    outcomes,
                    outcome -> outcome.message().scam() && outcome.fired().containsKey(check.id()));
            long inLegitimate = count(
                    outcomes,
                    outcome -> !outcome.message().scam() && outcome.fired().containsKey(check.id()));
            long failed = count(outcomes, outcome -> outcome.failed().contains(check.id()));
            report.append(String.format(
                    PT_BR,
                    "| %s `%s` | %s | %d | %d | %d | %s | %d |\n",
                    check.title(),
                    check.id(),
                    check.group(),
                    ran,
                    inScams,
                    inLegitimate,
                    precision(outcomes, check, inScams, inLegitimate),
                    failed));
        }

        report.append(String.format(PT_BR, "\n<details>\n<summary>As %d mensagens</summary>\n\n", outcomes.size()));
        messageTable(report, outcomes);
        report.append("\n</details>\n");

        Path target = Path.of("target", "corpus-report.md");
        Files.createDirectories(target.getParent());
        Files.writeString(target, report);
    }

    private static void messageTable(StringBuilder report, List<Outcome> outcomes) {
        report.append("| Rótulo | Veredito | Nota | Tipo | Sinais | Mensagem |\n|---|---|---|---|---|---|\n");
        for (Outcome outcome : outcomes) {
            report.append(String.format(
                    PT_BR,
                    "| %s%s | %s | %d | %s | %s | %s |\n",
                    outcome.message().scam() ? "golpe" : "legítima",
                    outcome.message().scam() == outcome.flagged() ? "" : " ❌",
                    outcome.assessment().verdict(),
                    outcome.assessment().score(),
                    outcome.typeCell(),
                    outcome.signals().stream().map(Signal::code).distinct().collect(Collectors.joining(", ")),
                    cell(outcome.message().text())));
        }
    }

    /** Of what one detector or rule found, the share in scams; a signal that never weighs on the score only informs. */
    private static String precision(List<Outcome> outcomes, Check check, long inScams, long inLegitimate) {
        if (inScams + inLegitimate == 0) {
            return "—";
        }
        boolean onlyInforms = outcomes.stream()
                .map(outcome -> outcome.fired().get(check.id()))
                .filter(Objects::nonNull)
                .allMatch(severity -> severity == Severity.INFO);
        return onlyInforms ? "só informa" : String.format(PT_BR, "%.0f%%", 100.0 * inScams / (inScams + inLegitimate));
    }

    private static long count(List<Outcome> outcomes, Predicate<Outcome> filter) {
        return outcomes.stream().filter(filter).count();
    }

    private static String met(boolean target) {
        return target ? "✅" : "❌";
    }

    /** One line of a Markdown table cell, so a message never breaks the table or turns into HTML. */
    private static String cell(String text) {
        return text.replace("|", "/")
                .replace("<", "&lt;")
                .replaceAll("\\s+", " ")
                .strip();
    }

    private record Metrics(double recall, double falsePositiveRate, double precision, double typeAccuracy) {}

    /** A detector or a combination rule, as a line of the per-detector table. */
    private record Check(String id, String title, String group, boolean rule) {}

    /**
     * @param ran the detectors that applied to the message
     * @param fired the detectors and rules that found something, each with its strongest severity
     * @param failed the detectors that errored or timed out
     */
    private record Outcome(
            Corpus.Message message,
            RiskAssessment assessment,
            List<Signal> signals,
            Set<String> ran,
            Map<String, Severity> fired,
            Set<String> failed) {

        boolean flagged() {
            return assessment.verdict() == Verdict.SUSPICIOUS || assessment.verdict() == Verdict.LIKELY_SCAM;
        }

        boolean rightType() {
            return assessment.scamType().name().equals(message.type());
        }

        /** A scam with an alert of the right type, or a legitimate message without an alert. */
        boolean right() {
            return message.scam() == flagged() && (message.type() == null || !flagged() || rightType());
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
