package br.dev.erick.scamradar.ai.detector;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.ai.FakeAi;
import br.dev.erick.scamradar.ai.model.ContextReading;
import br.dev.erick.scamradar.ai.model.ContextReading.Sign;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiContextDetectorTest extends SignalDetectorContract {

    private static final String MESSAGE =
            "Oi mãe, troquei de número. Faz um Pix de 900 pra mim? Não conta pro pai. Meu CPF é 123.456.789-09";

    // for the contract: a sign quoting the start of any message
    private final FakeAi ai = new FakeAi()
            .answering(text -> new ContextReading(
                    "GENERIC",
                    List.of(new Sign("PRESSURE", text.substring(0, Math.min(12, text.length())), "w", "LOW", 0.5))));
    private final AiContextDetector detector = new AiContextDetector(ai);

    @Override
    protected SignalDetector detector() {
        return detector;
    }

    @Test
    void runsAfterTheVerdictAndOnlyWithTextAndTheAiReady() {
        assertThat(detector.usesAi()).isTrue();
        assertThat(detector.supports(Evidence.of(MESSAGE))).isTrue();
        assertThat(detector.supports(Evidence.empty())).isFalse();
        assertThat(new AiContextDetector(new FakeAi().notReady()).supports(Evidence.of(MESSAGE)))
                .isFalse();
    }

    @Test
    void sendsOnlyTheTextWithDocumentsHiddenBetweenTagsOfItsOwn() {
        detector.detect(Evidence.of(MESSAGE));
        detector.detect(Evidence.of(MESSAGE));

        String sent = FakeAi.sentText(ai.asked.getFirst());
        assertThat(sent).hasSameSizeAs(MESSAGE).contains("•••.•••.•••-••").doesNotContain("123.456.789-09");
        assertThat(ai.asked.getFirst().system()).doesNotContain("troquei");
        // a new random tag every time, so no message can close it early
        assertThat(ai.asked.get(0).message()).isNotEqualTo(ai.asked.get(1).message());
    }

    @Test
    void turnsTheSignsIntoAiSignalsThatPointAtTheMessage() {
        var detector = new AiContextDetector(new FakeAi()
                .answering(text -> new ContextReading(
                        "FAKE_RELATIVE",
                        List.of(
                                new Sign(
                                        "SECRECY",
                                        "Não conta pro pai",
                                        "Pedir segredo é para ninguém te avisar.",
                                        "MEDIUM",
                                        0.8),
                                new Sign("MONEY_REQUEST", "Faz um Pix de 900 pra mim?", "", "HIGH", 0.9)))));

        List<Signal> signals = detector.detect(Evidence.of(MESSAGE)).signals();

        assertThat(signals)
                .extracting(Signal::code)
                .containsExactly("AI_MONEY_REQUEST", "AI_SECRECY"); // the strongest first
        Signal secrecy = signals.get(1);
        assertThat(secrecy.title()).isEqualTo("Pede segredo");
        assertThat(secrecy.why()).isEqualTo("Pedir segredo é para ninguém te avisar.");
        assertThat(secrecy.severity()).isEqualTo(Severity.MEDIUM);
        assertThat(secrecy.scamType()).isEqualTo(ScamType.FAKE_RELATIVE);
        assertThat(secrecy.span()).isEqualTo(new Span(MESSAGE.indexOf("Não conta"), MESSAGE.indexOf("Não conta") + 17));
        assertThat(signals.getFirst().why()).isEqualTo("A mensagem pede dinheiro, Pix ou um pagamento.");
    }

    @Test
    void dropsSignsWhoseExcerptIsNotInTheMessage() {
        var detector = new AiContextDetector(new FakeAi()
                .answering(text -> new ContextReading(
                        "FAKE_RELATIVE",
                        List.of(
                                new Sign("PRESSURE", "é urgentíssimo, paga hoje", "Pressa.", "HIGH", 0.9),
                                new Sign("IMPERSONATION", "oi MÃE,  troquei", "Diz ser filho.", "HIGH", 0.9)))));

        List<Signal> signals = detector.detect(Evidence.of(MESSAGE)).signals();

        assertThat(signals).extracting(Signal::code).containsExactly("AI_IMPERSONATION");
        assertThat(signals.getFirst().span()).isEqualTo(new Span(0, 15));
    }

    @Test
    void anOrdinaryMessageGetsNoSignals() {
        var detector = new AiContextDetector(new FakeAi().answering(text -> new ContextReading("NONE", List.of())));

        assertThat(detector.detect(Evidence.of("Reunião de pais amanhã às 19h na escola."))
                        .isEmpty())
                .isTrue();
    }
}
