package br.dev.erick.scamradar.payment.service;

import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.dto.PixXray;
import br.dev.erick.scamradar.payment.model.BrCode;
import br.dev.erick.scamradar.payment.model.PixCodeBuilder;
import br.dev.erick.scamradar.payment.parser.BrCodeParser;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PixServiceTest {

    private final PixService service = new PixService();

    @Test
    void readsTheCentralBankExample() {
        var xray = inspect(PixCodeBuilder.BCB_EXAMPLE);

        assertThat(xray.crcValid()).isTrue();
        assertThat(xray.receiverName()).isEqualTo("Fulano de Tal");
        assertThat(xray.receiverCity()).isEqualTo("BRASILIA");
        assertThat(xray.keyType()).isEqualTo("RANDOM");
        assertThat(xray.keyLabel()).isEqualTo("Chave aleatória");
        assertThat(xray.amount()).isNull();
        assertThat(xray.txid()).isNull();
        assertThat(xray.dynamic()).isFalse();
        assertThat(xray.problems()).isEmpty();
    }

    @Test
    void showsWhoReallyGetsTheMoney() {
        var code = aPixCode()
                .key("52998224725")
                .amount("189.90")
                .receiver("JOAO DA SILVA", "RECIFE")
                .txid("PEDIDO123")
                .build();

        var xray = inspect(code);

        assertThat(xray.receiverName()).isEqualTo("JOAO DA SILVA");
        assertThat(xray.receiverCity()).isEqualTo("RECIFE");
        assertThat(xray.amount()).isEqualByComparingTo(new BigDecimal("189.90"));
        assertThat(xray.keyType()).isEqualTo("CPF");
        assertThat(xray.personalKey()).isTrue();
        assertThat(xray.txid()).isEqualTo("PEDIDO123");
    }

    @Test
    void catchesAnEditedReceiverName() {
        String code = aPixCode().receiver("LOJA OFICIAL LTDA", "SAO PAULO").build();
        String tampered = code.replace("LOJA OFICIAL LTDA", "LOJA OFICIAL LTDB");

        var xray = inspect(tampered);

        assertThat(xray.crcValid()).isFalse();
        assertThat(xray.problems()).first().asString().contains("CRC");
    }

    @Test
    void readsDynamicCodesWithoutOpeningTheUrl() {
        var code = aPixCode()
                .dynamic("pix.banco-exemplo.com.br/qr/v2/9d36b84f-c70b-478f-b95c-12729b90ca25")
                .receiver("LOJA EXEMPLO", "SAO PAULO")
                .build();

        var xray = inspect(code);

        assertThat(xray.dynamic()).isTrue();
        assertThat(xray.singleUse()).isTrue();
        assertThat(xray.dynamicHost()).isEqualTo("pix.banco-exemplo.com.br");
        assertThat(xray.key()).isNull();
        assertThat(xray.problems()).isEmpty();
    }

    @Test
    void flagsAnInvalidKey() {
        var xray = inspect(aPixCode().key("00000000000").build());

        assertThat(xray.keyType()).isNull();
        assertThat(xray.problems()).contains("A chave Pix deste código não é válida.");
    }

    @Test
    void flagsAMissingReceiver() {
        var xray = inspect(aPixCode().receiver("", "SAO PAULO").build());

        assertThat(xray.problems()).contains("O código não diz quem recebe o dinheiro.");
    }

    @Test
    void staticCodesCanBeReused() {
        assertThat(inspect(PixCodeBuilder.BCB_EXAMPLE).singleUse()).isFalse();
    }

    @Test
    void flagsAForeignCurrency() {
        var xray = inspect(aPixCode().currency("840").build());

        assertThat(xray.problems()).contains("A moeda do código não é o real.");
    }

    @Test
    void flagsABrokenAmount() {
        var xray = inspect(aPixCode().amount("12,50").build());

        assertThat(xray.amount()).isNull();
        assertThat(xray.problems()).contains("O valor do código está em um formato inválido.");
    }

    @Test
    void requiresTheCrcToCloseThePayload() {
        String code = aPixCode().build();
        String crcMoved = code.substring(0, code.length() - 8) + "6304ABCD" + "5802BR";

        assertThat(BrCodeParser.parse(crcMoved))
                .get()
                .extracting(BrCode::crcValid)
                .isEqualTo(false);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "oi mae, me faz um pix",
                "000201010211",
                // an EMV code from another scheme (no br.gov.bcb.pix)
                "00020126300014com.example.pay0108abcdefgh5204000053039865802BR5903ABC6003RIO63040000"
            })
    void ignoresWhatIsNotAPixCode(String text) {
        assertThat(BrCodeParser.parse(text)).isEmpty();
    }

    @Test
    void readsWhatTheUserPasted() {
        var xray = service.inspect("  " + PixCodeBuilder.BCB_EXAMPLE + "  ");

        assertThat(xray.receiverName()).isEqualTo("Fulano de Tal");
    }

    @Test
    void explainsWhatIsNotAPixCode() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.inspect("me faz um pix"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("000201");
    }

    private PixXray inspect(String code) {
        return service.inspect(BrCodeParser.parse(code).orElseThrow());
    }
}
