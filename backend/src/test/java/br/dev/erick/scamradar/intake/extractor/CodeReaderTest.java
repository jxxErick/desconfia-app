package br.dev.erick.scamradar.intake.extractor;

import static br.dev.erick.scamradar.payment.model.BoletoBuilder.aBoleto;
import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.testing.TestFiles;
import java.io.IOException;
import org.junit.jupiter.api.Test;

/** QR codes and boleto bars read from pictures (RF03). */
class CodeReaderTest {

    private static final String PIX =
            aPixCode().receiver("MARIA GOLPE", "SAO PAULO").amount("150.00").build();
    private static final String BARCODE = aBoleto().amount("189.90").barcode().digits();

    @Test
    void readsAPixQrCode() {
        assertThat(CodeReader.read(TestFiles.qrCode(PIX, 400)))
                .containsExactly(new DecodedCode(CodeFormat.QR_CODE, PIX));
    }

    @Test
    void readsTheBarsOfABoleto() {
        assertThat(CodeReader.read(TestFiles.boletoBars(BARCODE)))
                .containsExactly(new DecodedCode(CodeFormat.ITF, BARCODE));
    }

    @Test
    void readsBarsPhotographedSideways() {
        assertThat(CodeReader.read(TestFiles.turned(TestFiles.boletoBars(BARCODE))))
                .containsExactly(new DecodedCode(CodeFormat.ITF, BARCODE));
    }

    @Test
    void ignoresShortRunsOfBarsThatAreNoBoleto() {
        assertThat(CodeReader.read(TestFiles.boletoBars("12345678901234"))).isEmpty();
    }

    @Test
    void readsAQrCodeSavedWithATransparentBackground() throws IOException {
        byte[] png = TestFiles.png(TestFiles.transparent(TestFiles.qrCode(PIX, 300)));

        assertThat(CodeReader.read(Pictures.read(png)))
                .extracting(DecodedCode::payload)
                .containsExactly(PIX);
    }

    @Test
    void readsEveryQrCodeOfAPrint() {
        String link = "https://premio-natal.top/resgate";
        var print = TestFiles.sideBySide(TestFiles.qrCode(PIX, 400), TestFiles.qrCode(link, 300));

        assertThat(CodeReader.read(print)).extracting(DecodedCode::payload).containsExactlyInAnyOrder(PIX, link);
    }

    @Test
    void findsNothingInABlankPicture() {
        assertThat(CodeReader.read(TestFiles.blank(200, 200))).isEmpty();
    }
}
