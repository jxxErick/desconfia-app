package br.dev.erick.scamradar.intake.extractor;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 * The way up a phone camera writes in a JPEG (EXIF tag 274). ImageIO ignores it, so a photo of a boleto taken with
 * the phone sideways would reach the OCR lying down.
 */
final class ExifOrientation {

    static final int UPRIGHT = 1;
    private static final int ORIENTATION_TAG = 0x0112;
    private static final int APP1 = 0xE1;
    private static final int START_OF_SCAN = 0xDA;
    private static final byte[] EXIF = {'E', 'x', 'i', 'f', 0, 0};

    private ExifOrientation() {}

    /** 1 (upright) to 8; 1 when the picture is not a JPEG or says nothing. */
    static int of(byte[] jpeg) {
        if (jpeg.length < 4 || (jpeg[0] & 0xFF) != 0xFF || (jpeg[1] & 0xFF) != 0xD8) {
            return UPRIGHT;
        }
        int offset = 2;
        while (offset + 4 <= jpeg.length && (jpeg[offset] & 0xFF) == 0xFF) {
            int marker = jpeg[offset + 1] & 0xFF;
            int length = unsigned16(jpeg, offset + 2, true);
            if (marker == START_OF_SCAN || length < 2) {
                return UPRIGHT;
            }
            int end = Math.min(jpeg.length, offset + 2 + length);
            if (marker == APP1 && startsWith(jpeg, offset + 4, EXIF)) {
                return fromTiff(jpeg, offset + 4 + EXIF.length, end);
            }
            offset += 2 + length;
        }
        return UPRIGHT;
    }

    /** The picture turned the way the camera says is up (only turns: mirrored photos stay as they are). */
    static BufferedImage upright(BufferedImage picture, int orientation) {
        int quarterTurns = switch (orientation) {
            case 3 -> 2;
            case 6 -> 1;
            case 8 -> 3;
            default -> 0;
        };
        if (quarterTurns == 0) {
            return picture;
        }
        int width = picture.getWidth();
        int height = picture.getHeight();
        boolean sideways = quarterTurns % 2 == 1;
        var turned =
                new BufferedImage(sideways ? height : width, sideways ? width : height, BufferedImage.TYPE_INT_RGB);
        var transform = new AffineTransform();
        switch (quarterTurns) {
            case 1 -> transform.translate(height, 0);
            case 2 -> transform.translate(width, height);
            default -> transform.translate(0, width);
        }
        transform.quadrantRotate(quarterTurns);
        Graphics2D graphics = turned.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, turned.getWidth(), turned.getHeight());
        graphics.drawImage(picture, transform, null);
        graphics.dispose();
        return turned;
    }

    private static int fromTiff(byte[] data, int start, int end) {
        if (start + 8 > end) {
            return UPRIGHT;
        }
        boolean bigEndian = data[start] == 'M' && data[start + 1] == 'M';
        boolean littleEndian = data[start] == 'I' && data[start + 1] == 'I';
        if (!bigEndian && !littleEndian) {
            return UPRIGHT;
        }
        long directory = start + unsigned32(data, start + 4, bigEndian);
        if (directory + 2 > end) {
            return UPRIGHT;
        }
        int entries = unsigned16(data, (int) directory, bigEndian);
        for (int i = 0; i < entries; i++) {
            int entry = (int) directory + 2 + i * 12;
            if (entry + 12 > end) {
                return UPRIGHT;
            }
            if (unsigned16(data, entry, bigEndian) == ORIENTATION_TAG) {
                int value = unsigned16(data, entry + 8, bigEndian);
                return value >= 1 && value <= 8 ? value : UPRIGHT;
            }
        }
        return UPRIGHT;
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        if (offset + prefix.length > data.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static int unsigned16(byte[] data, int offset, boolean bigEndian) {
        if (offset + 2 > data.length) {
            return 0;
        }
        int first = data[offset] & 0xFF;
        int second = data[offset + 1] & 0xFF;
        return bigEndian ? first << 8 | second : second << 8 | first;
    }

    private static long unsigned32(byte[] data, int offset, boolean bigEndian) {
        if (offset + 4 > data.length) {
            return Long.MAX_VALUE / 2;
        }
        long value = 0;
        for (int i = 0; i < 4; i++) {
            int index = bigEndian ? offset + i : offset + 3 - i;
            value = value << 8 | (data[index] & 0xFF);
        }
        return value;
    }
}
