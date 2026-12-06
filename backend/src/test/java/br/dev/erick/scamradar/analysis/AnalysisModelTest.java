package br.dev.erick.scamradar.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisSource;
import br.dev.erick.scamradar.analysis.model.AnalysisStatus;
import br.dev.erick.scamradar.analysis.model.CombinationRules;
import br.dev.erick.scamradar.analysis.model.DetectorReport;
import br.dev.erick.scamradar.analysis.model.DetectorResult;
import br.dev.erick.scamradar.analysis.model.DetectorRunStatus;
import br.dev.erick.scamradar.analysis.model.FileType;
import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.model.StoredFile;
import br.dev.erick.scamradar.analysis.model.VerdictBands;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AnalysisModelTest {

    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    private static Analysis analysis() {
        return new Analysis(
                UUID.randomUUID(), 7, "Mãe", AnalysisSource.SHARE, "texto", "abc", NOW, NOW.plusSeconds(90));
    }

    @Test
    void goesFromRunningToDoneWithTheVerdict() {
        Analysis analysis = analysis();
        analysis.addSignal("MSG_URGENCY", signal("MSG_URGENCY", new Span(0, 3)));
        analysis.addFinding("BOLETO", "{\"line\":\"1\"}");
        analysis.addRun("MSG_URGENCY", DetectorRunStatus.OK, 3);
        analysis.addRun("LINK_YOUNG_DOMAIN", DetectorRunStatus.TIMEOUT, 4000);

        analysis.complete(
                new RiskAssessment(31, Verdict.SUSPICIOUS, ScamType.GENERIC),
                new Explanation("Há sinais", List.of("Confira"), true),
                NOW.plusSeconds(2));

        assertThat(analysis.status()).isEqualTo(AnalysisStatus.DONE);
        assertThat(analysis.verdict()).isEqualTo(Verdict.SUSPICIOUS);
        assertThat(analysis.score()).isEqualTo(31);
        assertThat(analysis.summary()).isEqualTo("Há sinais");
        assertThat(analysis.whatToDo()).containsExactly("Confira");
        assertThat(analysis.aiUsed()).isTrue();
        assertThat(analysis.completedAt()).isEqualTo(NOW.plusSeconds(2));
        assertThat(analysis.signals().getFirst().toSignal().span()).isEqualTo(new Span(0, 3));
        assertThat(analysis.signals().getFirst().detectorId()).isEqualTo("MSG_URGENCY");
        assertThat(analysis.findings().getFirst().kind()).isEqualTo("BOLETO");
        assertThat(analysis.runs()).filteredOn(run -> run.notChecked()).hasSize(1);
        assertThat(analysis.runs().get(1).millis()).isEqualTo(4000);
    }

    @Test
    void failsAsInconclusive() {
        Analysis analysis = analysis();

        analysis.fail(NOW);

        assertThat(analysis.status()).isEqualTo(AnalysisStatus.FAILED);
        assertThat(analysis.verdict()).isEqualTo(Verdict.INCONCLUSIVE);
    }

    @Test
    void retentionErasesTheTextTheFilesAndTheXraysAndKeepsTheVerdict() {
        Analysis analysis = analysis();
        analysis.addSignal("MSG_URGENCY", signal("MSG_URGENCY", new Span(0, 3)));
        analysis.addFinding("PIX", "{\"key\":\"11987654321\"}");
        analysis.addRun("MSG_URGENCY", DetectorRunStatus.OK, 3);
        analysis.addFile(new StoredFile(
                "print.png", FileType.ofMediaType("image/png").orElseThrow(), 10, "abc", "analyses/x/1.png"));
        analysis.complete(
                new RiskAssessment(31, Verdict.SUSPICIOUS, ScamType.GENERIC),
                new Explanation("Há sinais", List.of("Confira"), false),
                NOW);
        analysis.markAiUsed();
        assertThat(analysis.purged()).isFalse();

        analysis.purgeContent(NOW.plusSeconds(90));

        assertThat(analysis.purged()).isTrue();
        assertThat(analysis.purgedAt()).isEqualTo(NOW.plusSeconds(90));
        assertThat(analysis.contentText()).isNull();
        assertThat(analysis.findings()).isEmpty();
        assertThat(analysis.files()).isEmpty();
        assertThat(analysis.signals()).hasSize(1);
        assertThat(analysis.runs()).hasSize(1);
        assertThat(analysis.verdict()).isEqualTo(Verdict.SUSPICIOUS);
        assertThat(analysis.score()).isEqualTo(31);
        assertThat(analysis.summary()).isEqualTo("Há sinais");
        assertThat(analysis.aiUsed()).isTrue();
        assertThat(analysis.belongsTo(7)).isTrue();
        assertThat(analysis.belongsTo(8)).isFalse();
        assertThat(analysis.ownerName()).isEqualTo("Mãe");
        assertThat(analysis.source()).isEqualTo(AnalysisSource.SHARE);
        assertThat(analysis.userId()).isEqualTo(7);
    }

    @Test
    void sumsUpDetectorResults() {
        var report = new DetectorReport(List.of(
                new DetectorResult("A", DetectorRunStatus.OK, 1, Detection.of(signal("A", null))),
                new DetectorResult("B", DetectorRunStatus.ERROR, 2, Detection.nothing())));

        assertThat(report.applicable()).isEqualTo(2);
        assertThat(report.failed()).isEqualTo(1);
        assertThat(report.signals()).hasSize(1);
        assertThat(report.findings()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(ScamType.class)
    void everyScamTypeIsExplained(ScamType type) {
        ScamTypeInfo info = ScamTypes.of(type);

        assertThat(info.title()).isNotBlank();
        assertThat(info.howItWorks()).isNotBlank();
        assertThat(info.whatToDo()).isNotEmpty();
        assertThat(info.signs()).isNotEmpty();
    }

    @Test
    void listsTheWholeCatalog() {
        assertThat(ScamTypes.all()).hasSize(ScamType.values().length);
    }

    @Test
    void bandsAreWhereTheDesignSays() {
        assertThat(VerdictBands.of(24)).isEqualTo(Verdict.NO_SIGNS);
        assertThat(VerdictBands.of(25)).isEqualTo(Verdict.SUSPICIOUS);
        assertThat(VerdictBands.of(59)).isEqualTo(Verdict.SUSPICIOUS);
        assertThat(VerdictBands.of(60)).isEqualTo(Verdict.LIKELY_SCAM);
    }

    @Test
    void ruleWithoutABrandInTheMessageStillReads() {
        var rule = CombinationRules.load().stream()
                .filter(candidate -> candidate.id().equals("BRAND_ASKS_FOR_DATA"))
                .findFirst()
                .orElseThrow();

        assertThat(rule.toSignal(List.of()).title()).isEqualTo("Fala em nome de uma empresa e pede seus dados");
    }

    @Test
    void scoresStayInsideTheGauge() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> new RiskAssessment(101, Verdict.LIKELY_SCAM, ScamType.GENERIC))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Signal signal(String code, Span span) {
        return new Signal(code, Severity.MEDIUM, 0.8, "t", "w", span, ScamType.GENERIC);
    }
}
