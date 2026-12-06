package br.dev.erick.scamradar.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.model.CombinationRules;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ScoringAndRulesTest {

    private static Signal signal(String code, Severity severity, double confidence, ScamType type) {
        return new Signal(code, severity, confidence, "t", "w", null, type);
    }

    private static Signal brand(String name) {
        return new Signal("MSG_BRAND_MENTION", Severity.INFO, 1.0, "t", "w", null, ScamType.GENERIC, name);
    }

    @Nested
    class Scoring {

        private final NoisyOrScoringPolicy policy = new NoisyOrScoringPolicy();

        private int score(List<Signal> signals) {
            return policy.assess(signals, Map.of(), true, 10, 0).score();
        }

        @Test
        void matchesTheWorkedExampleOfTheDesign() {
            var signals = List.of(
                    signal("MSG_NEW_NUMBER", Severity.HIGH, 0.9, ScamType.FAKE_RELATIVE),
                    signal("MSG_URGENCY", Severity.MEDIUM, 0.8, ScamType.GENERIC),
                    signal("MSG_PAYMENT_REQUEST", Severity.MEDIUM, 0.9, ScamType.GENERIC),
                    signal("FAKE_RELATIVE_MONEY", Severity.CRITICAL, 0.9, ScamType.FAKE_RELATIVE));

            var assessment = policy.assess(signals, Map.of(), true, 10, 0);

            assertThat(assessment.score()).isEqualTo(96);
            assertThat(assessment.verdict()).isEqualTo(Verdict.LIKELY_SCAM);
            assertThat(assessment.scamType()).isEqualTo(ScamType.FAKE_RELATIVE);
        }

        @Test
        void nothingFoundMeansNoSignsNeverSafe() {
            var assessment = policy.assess(List.of(), Map.of(), true, 10, 0);

            assertThat(assessment.score()).isZero();
            assertThat(assessment.verdict()).isEqualTo(Verdict.NO_SIGNS);
        }

        @Test
        void aStrongCriticalSignalForcesLikelyScam() {
            assertThat(score(List.of(signal("MSG_PASSWORD_REQUEST", Severity.CRITICAL, 0.8, ScamType.GENERIC))))
                    .isEqualTo(NoisyOrScoringPolicy.CRITICAL_FLOOR);
        }

        @Test
        void aMediumSignalAloneIsSuspicious() {
            var assessment = policy.assess(
                    List.of(signal("MSG_PAYMENT_REQUEST", Severity.MEDIUM, 0.9, ScamType.GENERIC)),
                    Map.of(),
                    true,
                    10,
                    0);

            assertThat(assessment.score()).isEqualTo(32);
            assertThat(assessment.verdict()).isEqualTo(Verdict.SUSPICIOUS);
        }

        @Test
        void brandMentionsAddNothing() {
            assertThat(score(List.of(brand("Itaú"), brand("Caixa")))).isZero();
        }

        @Test
        void theAiAloneReachesAtMostSuspicious() {
            var assessment = policy.assess(
                    List.of(
                            signal("AI_CONTEXT", Severity.CRITICAL, 1.0, ScamType.PHISHING),
                            signal("AI_CONTEXT_2", Severity.CRITICAL, 1.0, ScamType.PHISHING)),
                    Map.of(),
                    true,
                    10,
                    0);

            assertThat(assessment.score()).isEqualTo(50);
            assertThat(assessment.verdict()).isEqualTo(Verdict.SUSPICIOUS);
        }

        @Test
        void repeatedSignalsOfTheSameCodeCountOnce() {
            var once = List.of(signal("MSG_URGENCY", Severity.MEDIUM, 0.8, ScamType.GENERIC));
            var twice = List.of(once.getFirst(), once.getFirst());

            assertThat(score(twice)).isEqualTo(score(once));
        }

        @Test
        void aDetectorWithWeightZeroIsIgnored() {
            var signals = List.of(signal("MSG_URGENCY", Severity.MEDIUM, 0.8, ScamType.GENERIC));

            assertThat(policy.assess(signals, Map.of("MSG_URGENCY", 0.0), true, 10, 0)
                            .score())
                    .isZero();
        }

        @Test
        void aLightenedDetectorNoLongerForcesTheCriticalFloor() {
            var signals = List.of(signal("BOLETO_CHECK_DIGIT", Severity.CRITICAL, 0.85, ScamType.GENERIC));

            // at weight 1: 0.9 x 0.85 = 77, lifted to the floor
            assertThat(score(signals)).isEqualTo(NoisyOrScoringPolicy.CRITICAL_FLOOR);
            // at 0.5: 0.9 x 0.85 x 0.5 = 38, and 0.85 x 0.5 is below the 0.8 the floor asks for
            assertThat(policy.assess(signals, Map.of("BOLETO_CHECK_DIGIT", 0.5), true, 10, 0)
                            .score())
                    .isEqualTo(38);
        }

        @Test
        void moreWeightCanReachTheCriticalFloor() {
            var signals = List.of(signal("PIX_CRC_INVALID", Severity.CRITICAL, 0.7, ScamType.GENERIC));

            assertThat(score(signals)).isEqualTo(63);
            // 0.7 x 1.25 = 0.875: strong enough now
            assertThat(policy.assess(signals, Map.of("PIX_CRC_INVALID", 1.25), true, 10, 0)
                            .score())
                    .isEqualTo(NoisyOrScoringPolicy.CRITICAL_FLOOR);
        }

        @Test
        void admitsWhenItCouldNotLook() {
            assertThat(policy.assess(List.of(), Map.of(), false, 0, 0).verdict())
                    .isEqualTo(Verdict.INCONCLUSIVE);
            assertThat(policy.assess(List.of(), Map.of(), true, 4, 2).verdict()).isEqualTo(Verdict.INCONCLUSIVE);
        }

        @Test
        void keepsLikelyScamEvenWhenSomeChecksFailed() {
            var signals = List.of(signal("MSG_CODE_REQUEST", Severity.CRITICAL, 0.9, ScamType.ACCOUNT_TAKEOVER));

            assertThat(policy.assess(signals, Map.of(), true, 4, 3).verdict()).isEqualTo(Verdict.LIKELY_SCAM);
        }

        @Property(tries = 500)
        void aNewSignalNeverLowersTheScore(
                @ForAll("signalLists") List<Signal> signals, @ForAll("signals") Signal extra) {
            var more = new ArrayList<>(signals);
            more.add(extra);

            assertThat(score(more)).isGreaterThanOrEqualTo(score(signals));
        }

        @Property(tries = 300)
        void whateverTheWeightsANewSignalNeverLowersTheScore(
                @ForAll("signalLists") List<Signal> signals,
                @ForAll("signals") Signal extra,
                @ForAll("weightMaps") Map<String, Double> weights) {
            var more = new ArrayList<>(signals);
            more.add(extra);

            assertThat(policy.assess(more, weights, true, 10, 0).score())
                    .isGreaterThanOrEqualTo(
                            policy.assess(signals, weights, true, 10, 0).score());
        }

        @Provide
        Arbitrary<Map<String, Double>> weightMaps() {
            return Arbitraries.maps(
                            Arbitraries.of("MSG_URGENCY", "MSG_NEW_NUMBER", "LINK_X", "RULE"),
                            Arbitraries.doubles().between(0.25, 2))
                    .ofMaxSize(4);
        }

        @Provide
        Arbitrary<List<Signal>> signalLists() {
            return signals().list().ofMaxSize(8);
        }

        @Provide
        Arbitrary<Signal> signals() {
            Arbitrary<String> codes = Arbitraries.of("MSG_URGENCY", "MSG_NEW_NUMBER", "AI_CONTEXT", "LINK_X", "RULE");
            Arbitrary<Severity> severities = Arbitraries.of(Severity.class);
            Arbitrary<Double> confidences = Arbitraries.doubles().between(0, 1);
            return Combinators.combine(codes, severities, confidences)
                    .as((code, severity, confidence) -> signal(code, severity, confidence, ScamType.GENERIC));
        }
    }

    @Nested
    class MainScamType {

        private ScamType of(Signal... signals) {
            return NoisyOrScoringPolicy.mainScamType(List.of(signals), Map.of());
        }

        @Test
        void thePretextNamesTheScamEvenWhenTheLinkIsWorse() {
            assertThat(of(
                            signal("MSG_DELIVERY_FEE", Severity.MEDIUM, 0.85, ScamType.FAKE_DELIVERY_FEE),
                            signal("BRAND_LINK_OFF_DOMAIN", Severity.CRITICAL, 0.9, ScamType.PHISHING)))
                    .isEqualTo(ScamType.FAKE_DELIVERY_FEE);
        }

        @Test
        void withoutAPretextTheStrongestChannelNamesIt() {
            assertThat(of(
                            signal("LINK_LOOKALIKE", Severity.HIGH, 0.9, ScamType.PHISHING),
                            signal("PIX_PERSONAL_KEY_FOR_BRAND", Severity.HIGH, 0.85, ScamType.PIX_FRAUD)))
                    .isEqualTo(ScamType.PHISHING);
        }

        @Test
        void evidenceAddsUpPerType() {
            var code = signal("MSG_CODE_REQUEST", Severity.CRITICAL, 0.9, ScamType.ACCOUNT_TAKEOVER);
            var prize = signal("MSG_PRIZE", Severity.HIGH, 0.85, ScamType.FAKE_PRIZE);
            var prizeWithFee = signal("PRIZE_WITH_FEE", Severity.CRITICAL, 0.85, ScamType.FAKE_PRIZE);

            assertThat(of(code, prize)).isEqualTo(ScamType.ACCOUNT_TAKEOVER);
            assertThat(of(code, prize, prizeWithFee)).isEqualTo(ScamType.FAKE_PRIZE);
        }

        @Test
        void genericSignalsNameNothing() {
            assertThat(of(signal("MSG_URGENCY", Severity.MEDIUM, 0.8, ScamType.GENERIC)))
                    .isEqualTo(ScamType.GENERIC);
            assertThat(NoisyOrScoringPolicy.mainScamType(
                            List.of(signal("MSG_PRIZE", Severity.HIGH, 0.85, ScamType.FAKE_PRIZE)),
                            Map.of("MSG_PRIZE", 0.0)))
                    .isEqualTo(ScamType.GENERIC);
        }
    }

    @Nested
    class Rules {

        private final CombinationRuleEngine engine = new CombinationRuleEngine(CombinationRules.load());

        @Test
        void aRuleStaysOffWhenAnUnlessSignalIsThere() {
            var password = signal("MSG_PASSWORD_REQUEST", Severity.CRITICAL, 0.9, ScamType.GENERIC);
            var lookalike = signal("LINK_LOOKALIKE", Severity.HIGH, 0.9, ScamType.PHISHING);

            assertThat(engine.combine(List.of(brand("Bradesco"), password)))
                    .extracting(Signal::code)
                    .containsExactly("BRAND_ASKS_FOR_PASSWORD");
            assertThat(engine.combine(List.of(brand("Nubank"), password, lookalike)))
                    .extracting(Signal::code)
                    .doesNotContain("BRAND_ASKS_FOR_PASSWORD");
        }

        @Test
        void newNumberPlusMoneyIsTheFakeRelativeScam() {
            var extra = engine.combine(List.of(
                    signal("MSG_NEW_NUMBER", Severity.HIGH, 0.9, ScamType.FAKE_RELATIVE),
                    signal("MSG_PAYMENT_REQUEST", Severity.MEDIUM, 0.9, ScamType.GENERIC)));

            assertThat(extra).extracting(Signal::code).containsExactly("FAKE_RELATIVE_MONEY");
            assertThat(extra.getFirst().severity()).isEqualTo(Severity.CRITICAL);
        }

        @Test
        void needsAllTheSignalsOfTheRule() {
            assertThat(engine.combine(List.of(signal("MSG_NEW_NUMBER", Severity.HIGH, 0.9, ScamType.FAKE_RELATIVE))))
                    .isEmpty();
        }

        @Test
        void namesTheBrandInTheRuleTitle() {
            var extra = engine.combine(
                    List.of(brand("Itaú"), signal("LINK_LOOKALIKE", Severity.HIGH, 0.9, ScamType.PHISHING)));

            assertThat(extra.getFirst().title()).isEqualTo("Fala em nome de Itaú, mas o link não é de Itaú");
        }

        @Test
        void neverAddsARuleTwice() {
            var signals = List.of(
                    signal("MSG_URGENCY", Severity.MEDIUM, 0.8, ScamType.GENERIC),
                    signal("MSG_PAYMENT_REQUEST", Severity.MEDIUM, 0.9, ScamType.GENERIC),
                    signal("URGENT_PAYMENT", Severity.HIGH, 0.85, ScamType.GENERIC));

            assertThat(engine.combine(signals)).isEmpty();
        }
    }
}
