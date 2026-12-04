package br.dev.erick.scamradar.intake.extractor;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

/** Text and pictures of PDF pages, shared by the PDF reader and the OCR. */
final class PdfPages {

    // 300 dpi gives the thin bars of a boleto (about 0.25 mm) three pixels each, and OCR its best size
    private static final float RENDER_SCALE = 300f / 72f;
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");
    private static final Pattern BLANK_LINES = Pattern.compile("\\n\\s*\\n(\\s*\\n)+");

    private PdfPages() {}

    /** The text layer of pages first to last (counted from 1), tidied. */
    static String text(PDDocument document, int first, int last) throws IOException {
        var stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        stripper.setStartPage(first);
        stripper.setEndPage(last);
        return tidy(stripper.getText(document));
    }

    /** The page (counted from 0) as a gray picture. */
    static BufferedImage render(PDDocument document, int index) throws IOException {
        float scale = scaleFor(document.getPage(index).getCropBox());
        return new PDFRenderer(document).renderImage(index, scale, ImageType.GRAY);
    }

    // a page drawn huge on purpose would need gigabytes at 300 dpi: keep the picture within the decoding limit
    static float scaleFor(PDRectangle box) {
        float longest = Math.max(box.getWidth(), box.getHeight());
        return longest <= 0 ? RENDER_SCALE : Math.min(RENDER_SCALE, Pictures.MAX_SIDE / longest);
    }

    // PDF text (and OCR output) comes with runs of spaces and empty lines from the layout
    static String tidy(String text) {
        String lines = SPACES.matcher(text.replace("\r", "")).replaceAll(" ");
        return BLANK_LINES
                .matcher(String.join("\n", lines.lines().map(String::strip).toList()))
                .replaceAll("\n\n")
                .strip();
    }
}
