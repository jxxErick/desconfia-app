package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * PDFs sent for analysis (RF02, RF03): at most 5 pages and no password. The text of the pages goes to the evidence,
 * and each page is rendered to look for QR codes and boleto bars (the bars are drawn, not written).
 */
@Component
@Order(3)
public class PdfExtractor implements ContentExtractor {

    static final String MEDIA_TYPE = "application/pdf";
    static final int MAX_PAGES = 5;

    private static final Logger log = LoggerFactory.getLogger(PdfExtractor.class);
    // 300 dpi gives the thin bars of a boleto (about 0.25 mm) three pixels each
    private static final float RENDER_SCALE = 300f / 72f;
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern BLANK_LINES = Pattern.compile("\\n\\s*\\n(\\s*\\n)+");

    @Override
    public boolean supports(Submission submission) {
        return submission.files().stream().anyMatch(PdfExtractor::isPdf);
    }

    @Override
    public Extraction extract(Submission submission) {
        var texts = new ArrayList<String>();
        var codes = new ArrayList<DecodedCode>();
        for (SubmittedFile file : submission.files()) {
            if (!isPdf(file)) {
                continue;
            }
            try (PDDocument document = Loader.loadPDF(file.bytes())) {
                int pages = Math.min(document.getNumberOfPages(), MAX_PAGES);
                texts.add(textOf(document, pages));
                codes.addAll(codesOf(document, pages));
            } catch (IOException e) {
                log.warn("Could not read a PDF: {}", e.getClass().getSimpleName());
            }
        }
        return new Extraction(String.join("\n\n", texts), codes);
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

    private static String textOf(PDDocument document, int pages) throws IOException {
        var stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        stripper.setEndPage(pages);
        return tidy(stripper.getText(document));
    }

    private static List<DecodedCode> codesOf(PDDocument document, int pages) {
        var renderer = new PDFRenderer(document);
        var codes = new ArrayList<DecodedCode>();
        for (int page = 0; page < pages; page++) {
            try {
                float scale = scaleFor(document.getPage(page).getCropBox());
                codes.addAll(CodeReader.read(renderer.renderImage(page, scale, ImageType.GRAY)));
            } catch (IOException | RuntimeException e) {
                log.warn("Could not render a PDF page: {}", e.getClass().getSimpleName());
            }
        }
        return codes;
    }

    // a page drawn huge on purpose would need gigabytes at 300 dpi: keep the picture within the decoding limit
    static float scaleFor(PDRectangle box) {
        float longest = Math.max(box.getWidth(), box.getHeight());
        return longest <= 0 ? RENDER_SCALE : Math.min(RENDER_SCALE, Pictures.MAX_SIDE / longest);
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
