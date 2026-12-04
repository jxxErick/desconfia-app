package br.dev.erick.scamradar.intake.extractor;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.intake.service.OcrProvider;
import br.dev.erick.scamradar.testing.TestFiles;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The text of prints and scanned PDFs, read by OCR and marked as such (RF05). */
class OcrExtractorTest {

    private static final String UNREADABLE = "<unreadable>";

    private final FakeOcr ocr = new FakeOcr();
    private final OcrExtractor extractor = new OcrExtractor(ocr);

    @Test
    void readsTheTextOfPrintsAndPhotosAndMarksItAsOcr() {
        ocr.answers("Oi mãe, troquei de número\f", "Pague o boleto   hoje\n\n\n");
        var print = picture("print.png", "image/png", TestFiles.png(TestFiles.blank(40, 40)));
        var photo = picture("foto.jpg", "image/jpeg", TestFiles.jpeg(TestFiles.blank(40, 40)));

        var extraction = extractor.extract(new Submission("", List.of(print, photo)));

        assertThat(extraction.readByOcr()).isTrue();
        assertThat(extraction.text()).isEqualTo("Oi mãe, troquei de número\n\nPague o boleto hoje");
        assertThat(extraction.codes()).isEmpty();
    }

    @Test
    void readsOnlyThePdfPagesThatAreAPicture() {
        ocr.answers("Linha digitável lida da página");
        var typed = picture("boleto.pdf", PdfExtractor.MEDIA_TYPE, TestFiles.pdf("Boleto de cobrança"));
        var scanned = picture(
                "digitalizado.pdf",
                PdfExtractor.MEDIA_TYPE,
                TestFiles.pdfWithImage("", TestFiles.blank(300, 200), 400));

        var extraction = extractor.extract(new Submission("", List.of(typed, scanned)));

        assertThat(extraction.text()).isEqualTo("Linha digitável lida da página");
        assertThat(ocr.reads).isEqualTo(1);
    }

    @Test
    void takesTheAccentsOutOfAddressesOnly() {
        ocr.answers("Você ganhou! Acesse itaú.com.br/prêmio já.");
        var print = picture("print.png", "image/png", TestFiles.png(TestFiles.blank(40, 40)));

        assertThat(extractor.extract(new Submission("", List.of(print))).text())
                .isEqualTo("Você ganhou! Acesse itau.com.br/premio já.");
    }

    @Test
    void aPictureThatFailsDoesNotLoseTheOthers() {
        ocr.answers(UNREADABLE, "segunda imagem");
        var first = picture("1.png", "image/png", TestFiles.png(TestFiles.blank(40, 40)));
        var second = picture("2.png", "image/png", TestFiles.png(TestFiles.blank(40, 40)));

        assertThat(extractor.extract(new Submission("", List.of(first, second))).text())
                .isEqualTo("segunda imagem");
    }

    @Test
    void staysOutWhenTheOcrIsOffOrThereIsNothingToRead() {
        var print = picture("print.png", "image/png", TestFiles.png(TestFiles.blank(40, 40)));

        assertThat(extractor.supports(new Submission("", List.of(print)))).isTrue();
        assertThat(extractor.supports(Submission.text("só texto"))).isFalse();
        ocr.on = false;
        assertThat(extractor.supports(new Submission("", List.of(print)))).isFalse();
    }

    private static SubmittedFile picture(String name, String mediaType, byte[] bytes) {
        return new SubmittedFile(name, mediaType, bytes);
    }

    private static final class FakeOcr implements OcrProvider {

        private final Deque<String> answers = new ArrayDeque<>();
        private boolean on = true;
        private int reads;

        void answers(String... texts) {
            answers.addAll(List.of(texts));
        }

        @Override
        public boolean isOn() {
            return on;
        }

        @Override
        public String read(BufferedImage picture) {
            reads++;
            String answer = answers.poll();
            if (answer == null || answer.equals(UNREADABLE)) {
                throw new IllegalStateException("unreadable picture");
            }
            return answer;
        }
    }
}
