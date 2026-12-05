package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.PATTERNS;
import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.highlighted;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Payment requests, urgency, easy money, prizes, data requests and fake bank procedures. */
class MoneyAndPressureDetectorsTest {

    @Nested
    class PaymentRequest extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final PaymentRequestDetector detector = new PaymentRequestDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "consegue fazer um Pix pra mim?",
                    "Me faz uma transferência de 1.800",
                    "Pague a taxa de R$ 39,90 para liberar",
                    "Pagamento somente no Pix para a chave 11987654321",
                    "a chave é o CPF do nosso gerente",
                    "faça um depósito inicial de R$ 50",
                    "Me empresta 300 reais por Pix?",
                    "Para receber, pague só o frete de R$ 24,90",
                    "pague somente a taxa de liberação",
                    "preciso de um empréstimo de 500 reais",
                    "basta o pagamento antecipado do seguro",
                    "aconteceu uma coisa e preciso de R$ 800 agora",
                    "preciso de 1.500 reais até amanhã"
                })
        void firesWhenMoneyIsAskedFor(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Mãe, fiz o Pix do aluguel, confere aí?",
                    "Pode deixar que eu pago a conta de luz hoje no app",
                    "Nubank: seu boleto vence amanhã. Você pode pagar pelo app.",
                    "Pix recebido: R$ 150,00 de JOAO SILVA",
                    "Pague só quando receber o produto em casa.",
                    "Seu empréstimo de R$ 5.000 foi aprovado e já está na sua conta."
                })
        void staysQuietOnOrdinaryMoneyTalk(String text) {
            assertThat(fires(detector, text)).isFalse();
        }
    }

    @Nested
    class Urgency extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final UrgencyDetector detector = new UrgencyDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "URGENTE!!! Sua conta será encerrada",
                    "ligue imediatamente",
                    "desconto só hoje",
                    "pague em até 24 horas",
                    "seu acesso será bloqueado",
                    "Evite o corte de energia",
                    "vagas limitadas"
                })
        void firesOnPressure(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "seu cartão chega em até 7 dias úteis",
                    "a farmácia fica aberta até as 22h",
                    "chego atrasado hoje"
                })
        void staysQuietOnOrdinaryDeadlines(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void highlightsThePressure() {
            assertThat(highlighted(detector, "Atenção: desconto só hoje!")).isEqualTo("só hoje");
        }
    }

    @Nested
    class EasyMoney extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final EasyMoneyDetector detector = new EasyMoneyDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Ganhe de R$ 200 a R$ 800 por dia só curtindo vídeos",
                    "vaga avaliando produtos, renda extra",
                    "rendimento garantido",
                    "receba R$ 1.000 em 24 horas"
                })
        void firesOnEasyMoney(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @Test
        void staysQuietOnARealJobConversation() {
            assertThat(fires(detector, "A entrevista da vaga de caixa é na segunda às 9h"))
                    .isFalse();
        }
    }

    @Nested
    class Prize extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final PrizeDetector detector = new PrizeDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Seu CPF foi sorteado",
                    "você tem valores a receber",
                    "existe saldo de FGTS liberado no seu nome",
                    "98% de desconto só hoje",
                    "Você ganhou um iPhone 16"
                })
        void firesOnPrizes(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @Test
        void staysQuietOnAnOrdinaryDiscount() {
            assertThat(fires(detector, "camisas com 20% de desconto na loja do bairro"))
                    .isFalse();
        }
    }

    @Nested
    class DataRequest extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final DataRequestDetector detector = new DataRequestDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Atualize seus dados em itau-seguranca-app.com",
                    "Clique aqui e confirme seus dados",
                    "Faça a prova de vida pelo link",
                    "envie seus dados completos"
                })
        void firesOnDataRequests(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @Test
        void staysQuietOnAppointments() {
            assertThat(fires(detector, "Seu agendamento no Poupatempo foi confirmado para 05/12"))
                    .isFalse();
        }
    }

    @Nested
    class FakeProcedure extends br.dev.erick.scamradar.testing.SignalDetectorContract {

        private final FakeProcedureDetector detector = new FakeProcedureDetector(PATTERNS);

        @Override
        protected br.dev.erick.scamradar.analysis.spi.SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "faça um Pix de teste para a conta segura",
                    "Um motoboy irá até sua casa recolher o cartão",
                    "seu cartão foi clonado",
                    "aqui é da central de segurança do seu banco"
                })
        void firesOnProceduresNoBankDoes(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @Test
        void staysQuietOnARealBankNotice() {
            assertThat(fires(detector, "Bradesco: seu cartão foi enviado e chega em até 7 dias úteis."))
                    .isFalse();
        }
    }
}
