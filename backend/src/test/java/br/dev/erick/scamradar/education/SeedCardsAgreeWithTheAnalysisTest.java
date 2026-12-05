package br.dev.erick.scamradar.education;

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
import br.dev.erick.scamradar.education.model.SeedCard;
import br.dev.erick.scamradar.education.service.SeedCards;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The quiz teaches what the app does: the real detectors, rules and scoring (the pipeline of the corpus benchmark)
 * flag every scam card and name its scam, and stay quiet on the harmless ones.
 */
@IntegrationTest
class SeedCardsAgreeWithTheAnalysisTest {

    @Autowired
    DetectorRunner runner;

    @Autowired
    CombinationRuleEngine rules;

    @Autowired
    RiskScoringPolicy scoring;

    static Stream<Arguments> cards() {
        return SeedCards.all().stream().map(card -> Arguments.of(card.key(), card));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cards")
    void theAppGivesTheSameAnswer(String key, SeedCard card) {
        Evidence evidence = Evidence.of(card.text());
        DetectorReport report = runner.run(evidence, result -> {});
        List<Signal> signals = new ArrayList<>(report.signals());
        signals.addAll(rules.combine(signals));
        RiskAssessment assessment =
                scoring.assess(signals, Map.of(), !evidence.isEmpty(), report.applicable(), report.failed());
        boolean flagged = assessment.verdict() == Verdict.SUSPICIOUS || assessment.verdict() == Verdict.LIKELY_SCAM;
        String found = "%s, score %d, signals %s"
                .formatted(
                        assessment.verdict(),
                        assessment.score(),
                        signals.stream().map(Signal::code).distinct().collect(Collectors.joining(", ")));

        assertThat(flagged).as("%s flagged (%s)", key, found).isEqualTo(card.scam());
        if (card.scam()) {
            assertThat(assessment.scamType())
                    .as("%s scam type (%s)", key, found)
                    .isEqualTo(card.type());
        }
    }
}
