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

/** Delivery fees, Pix-only bargains and discounted bills: the stories that say which scam it is. */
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
}
