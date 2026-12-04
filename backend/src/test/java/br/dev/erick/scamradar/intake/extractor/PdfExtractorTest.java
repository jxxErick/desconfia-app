package br.dev.erick.scamradar.intake.extractor;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.testing.TestFiles;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** PDFs: at most 5 pages, no password, and their text reaches the evidence (RF02, RF03). */
class PdfExtractorTest {

    private final PdfExtractor extractor = new PdfExtractor();

    @Test
    void readsTheTextOfEveryPage() {
        var file = pdf("boleto.pdf", TestFiles.pdf("Pague até amanhã\nR$ 150,00", "Segunda página"));

        var extraction = extractor.extract(new Submission("", List.of(file)));

        assertThat(extraction.text()).contains("Pague até amanhã", "R$ 150,00", "Segunda página");
        assertThat(extraction.codes()).isEmpty();
    }

    @Test
    void onlyHandlesPdfs() {
        var image = new SubmittedFile("print.png", "image/png", TestFiles.png(TestFiles.blank(4, 4)));

        assertThat(extractor.supports(new Submission("", List.of(image)))).isFalse();
        assertThat(extractor.supports(Submission.text("oi"))).isFalse();
        assertThat(extractor.problemWith(image)).isEmpty();
    }

    @Test
    void acceptsUpToFivePages() {
        var five = pdf("cinco.pdf", TestFiles.pdf("1", "2", "3", "4", "5"));

        assertThat(extractor.problemWith(five)).isEmpty();
    }

    @Test
    void refusesMoreThanFivePagesSayingWhatToSend() {
        var six = pdf("extrato.pdf", TestFiles.pdf("1", "2", "3", "4", "5", "6"));

        assertThat(extractor.problemWith(six))
                .hasValueSatisfying(problem ->
                        assertThat(problem).contains("extrato.pdf", "6 páginas", "limite é 5", "página do boleto"));
    }

    @Test
    void asksForAPrintWhenThePdfHasAPassword() {
        var locked = pdf("fatura.pdf", TestFiles.passwordPdf("segredo"));

        assertThat(extractor.problemWith(locked))
                .hasValueSatisfying(problem -> assertThat(problem).contains("tem senha", "print"));
    }

    @Test
    void refusesABrokenPdf() {
        var broken = pdf("quebrado.pdf", "%PDF-1.7 isto não é um pdf".getBytes(StandardCharsets.ISO_8859_1));

        assertThat(extractor.problemWith(broken))
                .hasValueSatisfying(problem -> assertThat(problem).contains("Não consegui abrir", "quebrado.pdf"));
    }

    @Test
    void tidiesTheLayoutSpaces() {
        assertThat(PdfExtractor.tidy("  Banco   Itaú  \r\n\n\n\n  Valor:\tR$ 10,00 "))
                .isEqualTo("Banco Itaú\n\nValor: R$ 10,00");
    }

    private static SubmittedFile pdf(String name, byte[] bytes) {
        return new SubmittedFile(name, PdfExtractor.MEDIA_TYPE, bytes);
    }
}
