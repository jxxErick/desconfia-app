package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.PATTERNS;
import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.signals;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CredentialRequestDetectorTest extends SignalDetectorContract {

    private final CredentialRequestDetector detector = new CredentialRequestDetector(PATTERNS);

    @Override
    protected SignalDetector detector() {
        return detector;
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Te mandei um código de 6 dígitos por engano, pode me passar?",
                "informe o código de verificação que chegou por SMS",
                "me diga o código que você acabou de receber",
                "informe a senha do cartão e o código de segurança (CVV)",
                "deixe o cartão separado com a senha anotada",
                "me passa os números que chegaram aí?"
            })
    void firesWhenAskedForCodesOrPasswords(String text) {
        assertThat(fires(detector, text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Seu código de verificação do WhatsApp é 482-913. Não compartilhe este código com ninguém.",
                "Lembrei da senha do wi-fi, é a mesma de sempre",
                "O código do pedido é 48213"
            })
    void staysQuietWhenTheServiceItselfSendsTheCode(String text) {
        assertThat(fires(detector, text)).isFalse();
    }

    @Test
    void isCritical() {
        assertThat(signals(detector, "me passa o código que chegou").getFirst().severity())
                .isEqualTo(Severity.CRITICAL);
    }
}
