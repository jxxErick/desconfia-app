package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.highlighted;
import static br.dev.erick.scamradar.message.detector.Detectors.signals;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class BrandAndPhoneDetectorsTest {

    private static final Brands BRANDS = Brands.catalog();

    @Nested
    class BrandMention extends SignalDetectorContract {

        private final BrandMentionDetector detector = new BrandMentionDetector(BRANDS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void namesEachBrandWithoutAddingRisk() {
            var found = signals(detector, "Itaú: seu acesso será bloqueado. Bradesco também.");

            assertThat(found).extracting(Signal::subject).containsExactly("Itaú", "Bradesco");
            assertThat(found).extracting(Signal::severity).containsOnly(Severity.INFO);
            assertThat(found.getFirst().title()).isEqualTo("Fala em nome de Itaú");
        }

        @Test
        void highlightsTheBrandName() {
            assertThat(highlighted(detector, "Olá! Caixa informa: cartão bloqueado"))
                    .isEqualTo("Caixa informa");
        }

        @Test
        void staysQuietWithoutBrands() {
            assertThat(fires(detector, "Oi mãe, tudo bem?")).isFalse();
        }
    }

    @Nested
    class ForeignPhone extends SignalDetectorContract {

        private final ForeignPhoneDetector detector = new ForeignPhoneDetector();

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void firesOnNumbersFromAbroad() {
            assertThat(highlighted(detector, "fale com o RH no +1 (415) 555-0199"))
                    .isEqualTo("+1 (415) 555-0199");
        }

        @Test
        void staysQuietOnBrazilianNumbers() {
            assertThat(fires(detector, "liga no +55 11 98765-4321 ou (11) 3333-4444"))
                    .isFalse();
        }
    }
}
