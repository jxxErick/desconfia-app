package br.dev.erick.scamradar.intake.extractor;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * Opens prints and photos (JPEG, PNG and WebP) without trusting their size: the header is read first, and big
 * pictures are decoded at a reduced size, so a crafted file cannot take the server's memory.
 */
final class Pictures {

    /** More than a 50-megapixel photo is refused outright. */
    static final long MAX_PIXELS = 50_000_000L;

    /** Longest side actually decoded: plenty for QR codes, bars and text. */
    static final int MAX_SIDE = 4096;

    private Pictures() {}

    record Size(int width, int height) {

        long pixels() {
            return (long) width * height;
        }
    }

    /** Width and height from the header alone; empty when no reader understands the bytes. */
    static Optional<Size> sizeOf(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Optional<ImageReader> found = readerFor(input);
            if (found.isEmpty()) {
                return Optional.empty();
            }
            ImageReader reader = found.get();
            try {
                reader.setInput(input, true, true);
                return Optional.of(new Size(reader.getWidth(0), reader.getHeight(0)));
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** The picture the right way up (photos carry it in EXIF) and at most {@link #MAX_SIDE} pixels long. */
    static BufferedImage read(byte[] bytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = readerFor(input).orElseThrow(() -> new IOException("no reader for this picture"));
            try {
                reader.setInput(input, true, true);
                int longest = Math.max(reader.getWidth(0), reader.getHeight(0));
                int step = Math.max(1, (longest + MAX_SIDE - 1) / MAX_SIDE);
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return ExifOrientation.upright(reader.read(0, param), ExifOrientation.of(bytes));
            } finally {
                reader.dispose();
            }
        }
    }

    private static Optional<ImageReader> readerFor(ImageInputStream input) {
        if (input == null) {
            return Optional.empty();
        }
        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
        return readers.hasNext() ? Optional.of(readers.next()) : Optional.empty();
    }
}
