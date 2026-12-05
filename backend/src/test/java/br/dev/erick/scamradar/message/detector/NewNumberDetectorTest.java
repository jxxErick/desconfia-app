package br.dev.erick.scamradar.message.detector;

import static br.dev.erick.scamradar.message.detector.Detectors.PATTERNS;
import static br.dev.erick.scamradar.message.detector.Detectors.fires;
import static br.dev.erick.scamradar.message.detector.Detectors.highlighted;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NewNumberDetectorTest extends SignalDetectorContract {

    private final NewNumberDetector detector = new NewNumberDetector(PATTERNS);

    @Override
    protected SignalDetector detector() {
        return detector;
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Oi mãe, troquei de número 🙏 salva esse",
                "Pai, esse é meu número novo, o outro deu problema",
                "to com celular novo, anota esse numero",
                "tô usando esse número provisório",
                "salva meu novo contato",
                "perdi meu celular, esse é emprestado",
                "MUDEI DE CHIP",
                "Vó, tô usando o celular de um amigo",
                "tô falando do celular da minha namorada"
            })
    void firesWhenSomeoneSaysTheyChangedNumbers(String text) {
        assertThat(fires(detector, text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Chego aí no domingo pro almoço",
                "O número do pedido é 48213",
                "Anota aí a receita",
                "Vi no celular da minha amiga a foto do casamento"
            })
    void staysQuietOnOrdinaryMessages(String text) {
        assertThat(fires(detector, text)).isFalse();
    }

    @Test
    void highlightsWhereItSaysSo() {
        assertThat(highlighted(detector, "Oi mãe, troquei de número 🙏")).isEqualTo("troquei de número");
    }
}
