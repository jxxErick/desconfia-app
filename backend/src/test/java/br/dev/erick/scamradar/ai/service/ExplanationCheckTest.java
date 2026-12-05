package br.dev.erick.scamradar.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.ai.model.WrittenExplanation;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The last net under the AI: whatever it writes, the reader never sees reassurance or a contact it made up. */
class ExplanationCheckTest {

    private static final String SUMMARY = "A mensagem diz ser do seu filho com um número novo e já pede um Pix.";
    private static final List<String> STEPS = List.of("Não faça o Pix agora.", "Ligue para o número antigo da pessoa.");

    @Test
    void keepsAGoodExplanationCleanAndMarkedAsTheAis() {
        var answer = new WrittenExplanation(
                "  A mensagem diz ser do seu filho com um número novo\n\ne já pede um **Pix**. ",
                List.of("- **Não faça o Pix** agora.", "2) Ligue para o número antigo da pessoa.", "  "));

        Explanation explanation = ExplanationCheck.check(answer).orElseThrow();

        assertThat(explanation.summary()).isEqualTo(SUMMARY);
        assertThat(explanation.whatToDo()).containsExactlyElementsOf(STEPS);
        assertThat(explanation.writtenByAi()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Pode pagar sem medo, a cobrança é do banco mesmo.",
                "Fique tranquila: esta mensagem é segura e veio do seu banco.",
                "Não é golpe, é só um aviso do banco sobre a sua conta.",
                "O boleto é legítimo e pode ser pago até sexta-feira.",
                "Está tudo certo com esta mensagem, ela veio da loja.",
                "É seguro clicar no link para atualizar o seu cadastro."
            })
    void neverLetsTheAiReassure(String text) {
        assertThat(ExplanationCheck.check(new WrittenExplanation(text, STEPS))).isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, List.of(text))))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "O site parece oficial, mas o endereço não é do banco. Não é seguro clicar.",
                "Prometem lucro rápido e seguro, mas isso não existe. Não pague nada.",
                "A mensagem não é do seu banco: banco nenhum pede senha por mensagem.",
                "Não há dúvida: é o golpe do falso parente. Não pode pagar antes de falar com ele.",
                "Pedem R$ 1.500,00 em 3 vezes, com um código de 6 dígitos."
            })
    void letsTheAiDescribeTheTrick(String summary) {
        assertThat(ExplanationCheck.check(new WrittenExplanation(summary, STEPS)))
                .isPresent();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Ligue para a central no 0800 727 0099 e confirme o pedido.",
                "Ligue para o banco no 4004-4828 antes de pagar qualquer coisa.",
                "Confira no site www.banco-oficial.com.br antes de pagar.",
                "Mande um e-mail para atendimento@banco.com.br e pergunte.",
                "Consulte a dívida em gov.br antes de pagar qualquer coisa."
            })
    void neverShowsAContactTheAiWrote(String text) {
        assertThat(ExplanationCheck.check(new WrittenExplanation(text, STEPS))).isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, List.of(text))))
                .isEmpty();
    }

    @Test
    void rejectsWhatIsTooShortTooLongOrHasNoSteps() {
        assertThat(ExplanationCheck.check(new WrittenExplanation("É golpe.", STEPS)))
                .isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation("Golpe. ".repeat(100), STEPS)))
                .isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(null, STEPS))).isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, null)))
                .isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, List.of(" ", "**"))))
                .isEmpty();
        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, List.of("Não pague. ".repeat(30)))))
                .isEmpty();
    }

    @Test
    void keepsAtMostFiveSteps() {
        var steps = List.of("Passo um.", "Passo dois.", "Passo três.", "Passo quatro.", "Passo cinco.", "Passo seis.");

        assertThat(ExplanationCheck.check(new WrittenExplanation(SUMMARY, steps))
                        .orElseThrow()
                        .whatToDo())
                .hasSize(ExplanationCheck.MAX_STEPS)
                .doesNotContain("Passo seis.");
    }
}
