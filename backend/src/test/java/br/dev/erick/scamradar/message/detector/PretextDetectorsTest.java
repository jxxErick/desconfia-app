package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.PATTERNS;
import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.signals;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Delivery fees, Pix-only bargains, discounted bills, government threats and approved loans: the stories that say
 * which scam it is.
 */
class PretextDetectorsTest {

    @Nested
    class DeliveryFee extends SignalDetectorContract {

        private final DeliveryFeeDetector detector = new DeliveryFeeDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Correios: sua encomenda foi taxada e está retida",
                    "Sua mercadoria está aguardando pagamento do imposto de importação",
                    "Não conseguimos entregar seu pacote. Para reagendar, pague",
                    "Seu pedido Amazon está retido na alfândega",
                    "Pague a taxa de liberação de R$ 27,50"
                })
        void firesOnParcelsHeldForAFee(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Seu pedido #48213 foi enviado e chega até sexta-feira.",
                    "Correios: seu objeto foi entregue ao destinatário.",
                    "sua encomenda de verduras já está separada, pode buscar depois das 17h"
                })
        void staysQuietOnOrdinaryDeliveryNews(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void namesTheFakeDeliveryFee() {
            assertThat(signals(detector, "encomenda retida").getFirst().scamType())
                    .isEqualTo(ScamType.FAKE_DELIVERY_FEE);
        }
    }

    @Nested
    class PixOnlyDeal extends SignalDetectorContract {

        private final PixOnlyDealDetector detector = new PixOnlyDealDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Promoção relâmpago: air fryer por R$ 49,90, só hoje! Pagamento somente no Pix",
                    "Só no Pix: queima de estoque de celulares"
                })
        void firesOnBargainsThatOnlyTakePix(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"Mãe, fiz o Pix do aluguel", "Serasa: 98% de desconto só hoje! Quite pelo Pix"})
        void staysQuietWithoutTheBargainOrThePixOnly(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void namesTheFakeStore() {
            assertThat(signals(detector, "oferta só no pix").getFirst().scamType())
                    .isEqualTo(ScamType.FAKE_STORE);
        }
    }

    @Nested
    class BillDiscount extends SignalDetectorContract {

        private final BillDiscountDetector detector = new BillDiscountDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Sua fatura do cartão chegou com desconto especial!",
                    "sua dívida de R$ 1.240 tem 98% de desconto"
                })
        void firesOnDiscountedBills(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @Test
        void staysQuietOnAPlainBill() {
            assertThat(fires(detector, "Nubank: seu boleto de R$ 1.230,55 vence amanhã."))
                    .isFalse();
        }

        @Test
        void pointsToTheFakeBoleto() {
            assertThat(signals(detector, "fatura com desconto").getFirst().scamType())
                    .isEqualTo(ScamType.BOLETO_FRAUD);
        }
    }

    @Nested
    class GovernmentThreat extends SignalDetectorContract {

        private final GovernmentThreatDetector detector = new GovernmentThreatDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Receita Federal: seu CPF será cancelado por pendência na declaração",
                    "gov.br: seu benefício do INSS será bloqueado",
                    "Faça a prova de vida pelo link abaixo",
                    "A prova de vida está atrasada, acesse o site para não perder o pagamento",
                    "DETRAN: consta multa pendente no seu veículo",
                    "Pague hoje ou sua CNH será suspensa",
                    "Detran: seu licenciamento está pendente",
                    "Sua restituição do imposto de renda está retida",
                    "Seu nome foi inscrito na dívida ativa"
                })
        void firesOnThreatsInTheNameOfTheGovernment(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Mãe, a prova de vida do INSS agora é automática, não precisa mais ir ao banco",
                    "Paguei a multa do carro pelo app do Detran, já está tudo certo",
                    "Caixa: o pagamento do seu benefício foi creditado na sua conta.",
                    "o benefício do vô foi bloqueado, amanhã vou com ele no INSS",
                    "Pode me passar seu CPF e sua data de nascimento para o cadastro da farmácia?"
                })
        void staysQuietOnFamilyTalkAboutTheGovernment(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void namesTheFakeGovernmentNotice() {
            assertThat(signals(detector, "seu CPF está irregular").getFirst().scamType())
                    .isEqualTo(ScamType.FAKE_AGENCY);
        }
    }

    @Nested
    class LoanOffer extends SignalDetectorContract {

        private final LoanOfferDetector detector = new LoanOfferDetector(PATTERNS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Parabéns! Seu empréstimo consignado de R$ 12.000 foi aprovado",
                    "Crédito pré-aprovado para aposentados e pensionistas",
                    "Empréstimo sem consulta ao SPC, libere hoje",
                    "Sua margem consignável está disponível!",
                    "Para liberar o empréstimo, faça o depósito do seguro"
                })
        void firesOnLoansThatArriveApproved(String text) {
            assertThat(fires(detector, text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Pai, o empréstimo que eu pedi no banco foi aprovado, amanhã passo aí",
                    "Banco do Brasil: a parcela do seu consignado foi descontada hoje.",
                    "Me empresta 300 reais até sexta?",
                    "Comprei no cartão de crédito em 3 vezes"
                })
        void staysQuietOnOrdinaryLoanTalk(String text) {
            assertThat(fires(detector, text)).isFalse();
        }

        @Test
        void namesTheFakeLoan() {
            assertThat(signals(detector, "crédito pré-aprovado").getFirst().scamType())
                    .isEqualTo(ScamType.FAKE_LOAN);
        }
    }
}
