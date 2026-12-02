package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.PATTERNS;
import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.signals;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The SMS code (account takeover) and the password or card data (whatever scam asks for it). */
class CredentialDetectorsTest {

    @Nested
    class Code extends SignalDetectorContract {

        private final CodeRequestDetector detector = new CodeRequestDetector(PATTERNS);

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
                    "me passa os números que chegaram aí?"
                })
        void firesWhenAskedForTheSmsCode(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Seu código de verificação do WhatsApp é 482-913. Não compartilhe este código com ninguém.",
                    "O código do pedido é 48213",
                    "informe a senha do cartão e o código de segurança (CVV)"
                })
        void staysQuietWhenNoSmsCodeIsAskedFor(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void isACriticalAccountTakeover() {
            var signal = signals(detector, "me passa o código que chegou").getFirst();

            assertThat(signal.severity()).isEqualTo(Severity.CRITICAL);
            assertThat(signal.scamType()).isEqualTo(ScamType.ACCOUNT_TAKEOVER);
        }
    }

    @Nested
    class Password extends SignalDetectorContract {

        private final PasswordRequestDetector detector = new PasswordRequestDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "informe a senha do cartão e o código de segurança (CVV)",
                    "deixe o cartão separado com a senha anotada",
                    "Confirme sua senha e os dados do cartão no link"
                })
        void firesWhenAskedForPasswordsOrCardData(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Lembrei da senha do wi-fi, é a mesma de sempre",
                    "Nunca informe sua senha. Não passe a senha do cartão para ninguém."
                })
        void staysQuietWhenPasswordsAreOnlyTalkedAbout(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void isCriticalButLeavesTheScamToTheOtherSignals() {
            var signal = signals(detector, "me passa a senha do cartão").getFirst();

            assertThat(signal.severity()).isEqualTo(Severity.CRITICAL);
            assertThat(signal.scamType()).isEqualTo(ScamType.GENERIC);
        }
    }
}
