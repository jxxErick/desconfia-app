package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.intake.service.OcrProvider;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * The text of prints and photos, and of PDF pages that are only a picture (a scanned boleto), read by OCR (RF05). It
 * goes to the evidence marked as OCR, so payment and link checks know a letter or digit may be wrong.
 */
@Component
@Order(4)
public class OcrExtractor implements ContentExtractor {

    private static final Logger log = LoggerFactory.getLogger(OcrExtractor.class);

    private final OcrProvider ocr;

    public OcrExtractor(OcrProvider ocr) {
        this.ocr = ocr;
    }

    @Override
    public boolean supports(Submission submission) {
        return ocr.isOn()
                && submission.files().stream()
                        .anyMatch(file -> ImageExtractor.isImage(file) || PdfExtractor.isPdf(file));
    }

    @Override
    public Extraction extract(Submission submission) {
        var texts = new ArrayList<String>();
        for (SubmittedFile file : submission.files()) {
            try {
                if (ImageExtractor.isImage(file)) {
                    texts.add(ocr.read(Pictures.read(file.bytes())));
                } else if (PdfExtractor.isPdf(file)) {
                    texts.addAll(pagesWithoutText(file));
                }
            } catch (IOException | RuntimeException e) {
                log.warn("Could not read the text of a file: {}", e.getClass().getSimpleName());
            }
        }
        return Extraction.ocr(OcrText.tidy(String.join("\n\n", texts)));
    }

    // pages with a text layer were read exactly by the PDF reader; only the pictures of pages need OCR
    private List<String> pagesWithoutText(SubmittedFile file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.bytes())) {
            int pages = Math.min(document.getNumberOfPages(), PdfExtractor.MAX_PAGES);
            var texts = new ArrayList<String>();
            for (int page = 0; page < pages; page++) {
                if (PdfPages.text(document, page + 1, page + 1).isBlank()) {
                    texts.add(ocr.read(PdfPages.render(document, page)));
                }
            }
            return texts;
        }
    }
}
