package br.dev.erick.scamradar.intake.extractor;

import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.testing.TestFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;

/** Prints and photos: codes are read, and broken or gigantic pictures are refused before anything else (RF02). */
class ImageExtractorTest {

    private static final String PIX =
            aPixCode().receiver("MARIA GOLPE", "SAO PAULO").build();

    private final ImageExtractor extractor = new ImageExtractor();

    @Test
    void readsTheQrCodeOfAPrintAndOfAPhoto() {
        var print = image("print.png", "image/png", TestFiles.png(TestFiles.qrCode(PIX, 400)));
        var photo = image("foto.jpg", "image/jpeg", TestFiles.jpeg(TestFiles.qrCode(PIX, 600)));

        var extraction = extractor.extract(new Submission("", List.of(print, photo)));

        assertThat(extraction.text()).isEmpty();
        assertThat(extraction.codes())
                .containsExactly(new DecodedCode(CodeFormat.QR_CODE, PIX), new DecodedCode(CodeFormat.QR_CODE, PIX));
    }

    @Test
    void onlyHandlesPictures() {
        var pdf = new SubmittedFile("boleto.pdf", "application/pdf", TestFiles.pdf("boleto"));

        assertThat(extractor.supports(new Submission("", List.of(pdf)))).isFalse();
        assertThat(extractor.supports(Submission.text("oi"))).isFalse();
        assertThat(extractor.problemWith(pdf)).isEmpty();
    }

    @Test
    void acceptsAPictureOfNormalSize() {
        var print = image("print.png", "image/png", TestFiles.png(TestFiles.blank(1080, 2400)));

        assertThat(extractor.problemWith(print)).isEmpty();
    }

    @Test
    void refusesAPictureThatDoesNotOpen() {
        byte[] signatureOnly = Arrays.copyOf(TestFiles.png(TestFiles.blank(10, 10)), 12);
        var broken = image("quebrada.png", "image/png", signatureOnly);

        assertThat(extractor.problemWith(broken))
                .hasValueSatisfying(problem -> assertThat(problem).contains("Não consegui abrir", "quebrada.png"));
    }

    @Test
    void refusesAGiganticPictureByItsHeaderAlone() {
        var bomb = image("bomba.png", "image/png", pngHeader(20_000, 20_000));

        assertThat(extractor.problemWith(bomb))
                .hasValueSatisfying(problem -> assertThat(problem).contains("bomba.png", "grande demais"));
    }

    @Test
    void decodesBigPicturesAtAReducedSize() throws IOException {
        var wide = Pictures.read(TestFiles.png(TestFiles.blank(9000, 20)));

        assertThat(wide.getWidth()).isLessThanOrEqualTo(Pictures.MAX_SIDE);
        assertThat(wide.getHeight()).isEqualTo(7);
    }

    @Test
    void aPictureCutInTheMiddleGivesNoCodesInsteadOfAnError() {
        byte[] whole = TestFiles.png(TestFiles.qrCode(PIX, 400));
        var cut = image("cortada.png", "image/png", Arrays.copyOf(whole, whole.length / 2));

        assertThat(extractor.extract(new Submission("", List.of(cut))).codes()).isEmpty();
    }

    private static SubmittedFile image(String name, String mediaType, byte[] bytes) {
        return new SubmittedFile(name, mediaType, bytes);
    }

    // a PNG that announces its size and has no pixels: the header is all a decompression bomb needs to show
    private static byte[] pngHeader(int width, int height) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        byte[] header = ByteBuffer.allocate(13)
                .putInt(width)
                .putInt(height)
                .put(new byte[] {8, 2, 0, 0, 0})
                .array();
        chunk(out, "IHDR", header);
        chunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        var crc = new CRC32();
        crc.update(name);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(name);
        out.writeBytes(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }
}
