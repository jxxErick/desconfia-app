package br.dev.erick.scamradar.testing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;

/** Synthetic prints and PDFs built in memory: the repository is public, so no real file is ever versioned. */
public final class TestFiles {

    private static final float MARGIN = 50;
    private static final float LEADING = 16;
    private static final float FONT_SIZE = 11;

    private TestFiles() {}

    /** One page per text; lines split on '\n'. */
    public static byte[] pdf(String... pages) {
        try (var document = new PDDocument()) {
            for (String text : pages) {
                addTextPage(document, text);
            }
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A page with some text on top and an image (a QR code, boleto bars) under it. */
    public static byte[] pdfWithImage(String text, BufferedImage image, float widthPoints) {
        try (var document = new PDDocument()) {
            var page = new PDPage();
            document.addPage(page);
            var picture = LosslessFactory.createFromImage(document, image);
            float height = widthPoints * image.getHeight() / image.getWidth();
            try (var content = new PDPageContentStream(document, page)) {
                writeLines(content, text, page.getMediaBox().getHeight() - MARGIN);
                content.drawImage(picture, MARGIN, MARGIN + 200, widthPoints, height);
            }
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Opens only with the password: the app asks for a print instead. */
    public static byte[] passwordPdf(String text) {
        try (var document = new PDDocument()) {
            addTextPage(document, text);
            var policy = new StandardProtectionPolicy("dono", "senha", new AccessPermission());
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static byte[] png(BufferedImage image) {
        return encode(image, "png");
    }

    public static byte[] jpeg(BufferedImage image) {
        var rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        graphics.drawImage(image, 0, 0, Color.WHITE, null);
        graphics.dispose();
        return encode(rgb, "jpg");
    }

    /** A plain white picture, for tests that only care about the format. */
    public static BufferedImage blank(int width, int height) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }

    private static void addTextPage(PDDocument document, String text) throws IOException {
        var page = new PDPage();
        document.addPage(page);
        try (var content = new PDPageContentStream(document, page)) {
            writeLines(content, text, page.getMediaBox().getHeight() - MARGIN);
        }
    }

    private static void writeLines(PDPageContentStream content, String text, float top) throws IOException {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), FONT_SIZE);
        content.newLineAtOffset(MARGIN, top);
        for (String line : text.split("\n", -1)) {
            content.showText(line);
            content.newLineAtOffset(0, -LEADING);
        }
        content.endText();
    }

    private static byte[] save(PDDocument document) throws IOException {
        var out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }

    private static byte[] encode(BufferedImage image, String format) {
        try {
            var out = new ByteArrayOutputStream();
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalStateException("no writer for " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
