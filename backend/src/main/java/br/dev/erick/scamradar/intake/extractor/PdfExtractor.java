package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** PDFs sent for analysis (RF02, RF03): at most 5 pages and no password; the text of the pages goes to the evidence. */
@Component
@Order(3)
public class PdfExtractor implements ContentExtractor {

    static final String MEDIA_TYPE = "application/pdf";
    static final int MAX_PAGES = 5;

    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern BLANK_LINES = Pattern.compile("\\n\\s*\\n(\\s*\\n)+");

    @Override
    public boolean supports(Submission submission) {
        return submission.files().stream().anyMatch(PdfExtractor::isPdf);
    }

    @Override
    public Extraction extract(Submission submission) {
        var texts = new ArrayList<String>();
        for (SubmittedFile file : submission.files()) {
            if (isPdf(file)) {
                texts.add(textOf(file));
            }
        }
        return Extraction.text(String.join("\n\n", texts));
    }

    @Override
    public Optional<String> problemWith(SubmittedFile file) {
        if (!isPdf(file)) {
            return Optional.empty();
        }
        try (PDDocument document = Loader.loadPDF(file.bytes())) {
            int pages = document.getNumberOfPages();
            if (pages == 0) {
                return Optional.of("O PDF \"" + file.name() + "\" está vazio.");
            }
            if (pages > MAX_PAGES) {
                return Optional.of("O PDF \"" + file.name() + "\" tem " + pages + " páginas, e o limite é " + MAX_PAGES
                        + ". Mande só a página do boleto (ou um print dela).");
            }
            return Optional.empty();
        } catch (InvalidPasswordException e) {
            return Optional.of("O PDF \"" + file.name()
                    + "\" tem senha. Abra o PDF no celular, tire um print da página e mande o print.");
        } catch (IOException e) {
            return Optional.of("Não consegui abrir o PDF \"" + file.name()
                    + "\": ele pode estar danificado. Tente mandar um print da página.");
        }
    }

    static boolean isPdf(SubmittedFile file) {
        return MEDIA_TYPE.equals(file.mediaType());
    }

    private static String textOf(SubmittedFile file) {
        try (PDDocument document = Loader.loadPDF(file.bytes())) {
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setEndPage(Math.min(document.getNumberOfPages(), MAX_PAGES));
            return tidy(stripper.getText(document));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read a PDF", e);
        }
    }

    // PDF text comes with runs of spaces and empty lines from the layout
    static String tidy(String text) {
        String lines = SPACES.matcher(text.replace("\r", "")).replaceAll(" ");
        return BLANK_LINES
                .matcher(String.join("\n", lines.lines().map(String::strip).toList()))
                .replaceAll("\n\n")
                .strip();
    }
}
