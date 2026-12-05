package br.dev.erick.scamradar.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.UploadedFile;
import br.dev.erick.scamradar.analysis.model.ContentHash;
import br.dev.erick.scamradar.analysis.model.FileType;
import br.dev.erick.scamradar.analysis.model.StoredFile;
import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.shared.config.FileProperties;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import br.dev.erick.scamradar.testing.TestFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Files are accepted by their bytes and limits, then kept under a generated name (RF02, RNF04). */
class AnalysisUploadsTest {

    private static final AnalysisProperties PROPERTIES = new AnalysisProperties(
            Duration.ofSeconds(1),
            Duration.ofSeconds(2),
            90,
            Duration.ofMinutes(1),
            3,
            Duration.ofSeconds(5),
            Duration.ofSeconds(5));

    @TempDir
    Path folder;

    @Test
    void typesEachFileByItsBytesNotByItsName() {
        byte[] png = TestFiles.png(TestFiles.blank(4, 4));

        List<SubmittedFile> files = uploads().check(List.of(new UploadedFile("boleto.pdf", png)));

        assertThat(files).singleElement().satisfies(file -> {
            assertThat(file.mediaType()).isEqualTo("image/png");
            assertThat(file.name()).isEqualTo("boleto.pdf");
        });
    }

    @Test
    void refusesWhatIsNotAPrintPhotoOrPdf() {
        var svg = new UploadedFile("print.png", "<svg/>".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> uploads().check(List.of(svg)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("\"print.png\" não é um print, uma foto nem um PDF");
    }

    @Test
    void refusesEmptyFilesAndTooManyFiles() {
        byte[] png = TestFiles.png(TestFiles.blank(4, 4));
        var four = List.of(
                new UploadedFile("1.png", png),
                new UploadedFile("2.png", png),
                new UploadedFile("3.png", png),
                new UploadedFile("4.png", png));

        assertThatThrownBy(() -> uploads().check(four)).hasMessage("Mande no máximo 3 arquivos por vez.");
        assertThatThrownBy(() -> uploads().check(List.of(new UploadedFile("vazio.png", new byte[0]))))
                .hasMessage("O arquivo \"vazio.png\" está vazio.");
    }

    @Test
    void anExtractorCanRefuseItsOwnKindOfFile() {
        ContentExtractor picky = new ContentExtractor() {
            @Override
            public boolean supports(Submission submission) {
                return false;
            }

            @Override
            public Extraction extract(Submission submission) {
                return Extraction.text("");
            }

            @Override
            public Optional<String> problemWith(SubmittedFile file) {
                return Optional.of("O PDF \"" + file.name() + "\" tem senha.");
            }
        };
        var uploads = new AnalysisUploads(List.of(picky), storage(), PROPERTIES);

        assertThatThrownBy(() -> uploads.check(List.of(new UploadedFile("fatura.pdf", TestFiles.pdf("oi")))))
                .hasMessage("O PDF \"fatura.pdf\" tem senha.");
    }

    @Test
    void storesTheBytesUnderAGeneratedNameAndCanDiscardThem() throws Exception {
        var uploads = uploads();
        byte[] pdf = TestFiles.pdf("oi");
        UUID id = UUID.randomUUID();

        List<StoredFile> stored = uploads.store(id, uploads.check(List.of(new UploadedFile("../../etc/passwd", pdf))));

        assertThat(stored).singleElement().satisfies(file -> {
            assertThat(file.path()).isEqualTo("analyses/" + id + "/1.pdf");
            assertThat(file.name()).isEqualTo("passwd");
            assertThat(file.type()).isEqualTo(FileType.PDF);
            assertThat(file.size()).isEqualTo(pdf.length);
            assertThat(file.sha256()).isEqualTo(ContentHash.sha256(pdf));
        });
        assertThat(uploads.read("analyses/" + id + "/1.pdf")).isEqualTo(pdf);

        uploads.discard(id);

        assertThat(Files.exists(folder.resolve("analyses").resolve(id.toString())))
                .isFalse();
    }

    @Test
    void showsBackOnlyTheNameOfTheFile() {
        assertThat(AnalysisUploads.displayName("C:\\fakepath\\print.png")).isEqualTo("print.png");
        assertThat(AnalysisUploads.displayName("a/b/boleto\u0000.pdf")).isEqualTo("boleto.pdf");
        assertThat(AnalysisUploads.displayName("   ")).isEqualTo("arquivo");
        assertThat(AnalysisUploads.displayName("x".repeat(300))).hasSize(120);
    }

    private AnalysisUploads uploads() {
        return new AnalysisUploads(List.of(), storage(), PROPERTIES);
    }

    private FileStorageService storage() {
        return new FileStorageService(new FileProperties(folder.toString()));
    }
}
