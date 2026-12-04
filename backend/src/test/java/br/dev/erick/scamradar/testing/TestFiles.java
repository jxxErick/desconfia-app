package br.dev.erick.scamradar.testing;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.Writer;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.ITFWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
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

    /** A phone screenshot with these lines of text, in light or dark mode: what the OCR gets from a print. */
    public static BufferedImage print(boolean darkMode, String... lines) {
        int lineHeight = 56;
        var image = new BufferedImage(1080, 80 + lines.length * lineHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(darkMode ? new Color(0x11, 0x1B, 0x21) : Color.WHITE);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 30));
        graphics.setColor(darkMode ? new Color(0xE9, 0xED, 0xEF) : new Color(0x11, 0x1B, 0x21));
        for (int i = 0; i < lines.length; i++) {
            graphics.drawString(lines[i], 40, 70 + i * lineHeight);
        }
        graphics.dispose();
        return image;
    }

    /** A QR code as a screen shows it: black squares on white, with the quiet zone around. */
    public static BufferedImage qrCode(String payload, int size) {
        return draw(
                new QRCodeWriter(),
                payload,
                BarcodeFormat.QR_CODE,
                size,
                size,
                Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 4));
    }

    /** The bars of a boleto: Interleaved 2 of 5 with the 44 digits of the barcode, three pixels per thin bar. */
    public static BufferedImage boletoBars(String digits) {
        return draw(new ITFWriter(), digits, BarcodeFormat.ITF, 1500, 160, Map.of(EncodeHintType.MARGIN, 20));
    }

    /** The picture turned a quarter, as a photo taken with the phone sideways. */
    public static BufferedImage turned(BufferedImage image) {
        var turned = new BufferedImage(image.getHeight(), image.getWidth(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                turned.setRGB(image.getHeight() - 1 - y, x, image.getRGB(x, y));
            }
        }
        return turned;
    }

    /** Black where the picture is dark and see-through everywhere else, like a QR code saved as PNG. */
    public static BufferedImage transparent(BufferedImage image) {
        var clear = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                boolean dark = (image.getRGB(x, y) & 0xFF) < 128;
                clear.setRGB(x, y, dark ? 0xFF000000 : 0x00000000);
            }
        }
        return clear;
    }

    /** Pictures side by side on white, like a print with two codes. */
    public static BufferedImage sideBySide(BufferedImage left, BufferedImage right) {
        var both = blank(left.getWidth() + right.getWidth(), Math.max(left.getHeight(), right.getHeight()));
        Graphics2D graphics = both.createGraphics();
        graphics.drawImage(left, 0, 0, null);
        graphics.drawImage(right, left.getWidth(), 0, null);
        graphics.dispose();
        return both;
    }

    private static BufferedImage draw(
            Writer writer, String contents, BarcodeFormat format, int width, int height, Map<EncodeHintType, ?> hints) {
        try {
            BitMatrix matrix = writer.encode(contents, format, width, height, hints);
            var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            return image;
        } catch (WriterException e) {
            throw new IllegalArgumentException(e);
        }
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
