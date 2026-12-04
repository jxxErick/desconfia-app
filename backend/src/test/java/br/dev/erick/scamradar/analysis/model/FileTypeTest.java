package br.dev.erick.scamradar.analysis.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.testing.TestFiles;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The type comes from the first bytes, never from the name (RNF04). */
class FileTypeTest {

    @Test
    void recognizesTheAcceptedFormatsByTheirBytes() {
        assertThat(FileType.sniff(TestFiles.png(TestFiles.blank(4, 4)))).contains(FileType.PNG);
        assertThat(FileType.sniff(TestFiles.jpeg(TestFiles.blank(4, 4)))).contains(FileType.JPEG);
        assertThat(FileType.sniff(TestFiles.pdf("oi"))).contains(FileType.PDF);
        assertThat(FileType.sniff(webpHeader())).contains(FileType.WEBP);
    }

    @Test
    void acceptsAPdfMarkAfterAFewStrayBytes() {
        byte[] withPrefix = ("\n\n" + new String(TestFiles.pdf("oi"), StandardCharsets.ISO_8859_1))
                .getBytes(StandardCharsets.ISO_8859_1);

        assertThat(FileType.sniff(withPrefix)).contains(FileType.PDF);
    }

    @Test
    void refusesAnythingElseWhateverItIsCalled() {
        assertThat(FileType.sniff("<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(FileType.sniff("GIF89a....".getBytes(StandardCharsets.US_ASCII)))
                .isEmpty();
        assertThat(FileType.sniff("RIFF....WAVE".getBytes(StandardCharsets.US_ASCII)))
                .isEmpty();
        assertThat(FileType.sniff(new byte[] {(byte) 0xFF, (byte) 0xD8})).isEmpty();
        assertThat(FileType.sniff(new byte[0])).isEmpty();
    }

    @Test
    void knowsTheMediaTypeAndExtensionOfEachFormat() {
        assertThat(FileType.ofMediaType("image/webp")).contains(FileType.WEBP);
        assertThat(FileType.ofMediaType("image/svg+xml")).isEmpty();
        assertThat(FileType.PDF.extension()).isEqualTo("pdf");
        assertThat(FileType.PDF.isImage()).isFalse();
        assertThat(FileType.JPEG.isImage()).isTrue();
    }

    private static byte[] webpHeader() {
        return "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.US_ASCII);
    }
}
