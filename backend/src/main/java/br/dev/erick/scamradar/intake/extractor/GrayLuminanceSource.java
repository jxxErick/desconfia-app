package br.dev.erick.scamradar.intake.extractor;

import com.google.zxing.LuminanceSource;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;

/**
 * A picture as ZXing wants it: one byte of light per pixel, row by row. Can turn sideways, so bars photographed on
 * their side are still read (ZXing's own BufferedImage source lives in an extra artifact).
 */
final class GrayLuminanceSource extends LuminanceSource {

    private final byte[] pixels;

    private GrayLuminanceSource(byte[] pixels, int width, int height) {
        super(width, height);
        this.pixels = pixels;
    }

    static GrayLuminanceSource of(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        var gray = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = gray.createGraphics();
        // transparent prints (QR codes saved as PNG) would turn black on a gray canvas
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        byte[] pixels = ((DataBufferByte) gray.getRaster().getDataBuffer()).getData();
        return new GrayLuminanceSource(pixels, width, height);
    }

    @Override
    public byte[] getRow(int y, byte[] row) {
        int width = getWidth();
        byte[] target = row == null || row.length < width ? new byte[width] : row;
        System.arraycopy(pixels, y * width, target, 0, width);
        return target;
    }

    @Override
    public byte[] getMatrix() {
        return pixels;
    }

    @Override
    public boolean isRotateSupported() {
        return true;
    }

    @Override
    public LuminanceSource rotateCounterClockwise() {
        int width = getWidth();
        int height = getHeight();
        var rotated = new byte[pixels.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                rotated[(width - 1 - x) * height + y] = pixels[y * width + x];
            }
        }
        return new GrayLuminanceSource(rotated, height, width);
    }
}
