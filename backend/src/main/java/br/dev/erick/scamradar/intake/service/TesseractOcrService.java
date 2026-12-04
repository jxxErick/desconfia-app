package br.dev.erick.scamradar.intake.service;

import br.dev.erick.scamradar.intake.config.OcrProperties;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * OCR on this machine with the Tesseract program and its Portuguese model (RF05). The picture goes through a pipe,
 * never a temporary file, and nothing leaves the machine. Logs never carry the text that was read.
 */
@Service
public class TesseractOcrService implements OcrProvider {

    private static final Logger log = LoggerFactory.getLogger(TesseractOcrService.class);
    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration OUTPUT_GRACE = Duration.ofSeconds(5);
    // small pictures (compressed by the messenger) read better twice as big
    private static final int SMALL_SIDE = 1000;
    private static final int DARK = 128;

    private final OcrProperties properties;
    private final boolean on;

    public TesseractOcrService(OcrProperties properties) {
        this.properties = properties;
        this.on = properties.enabled() && installed(properties);
        if (properties.enabled() && !on) {
            log.warn(
                    "OCR is on, but '{}' with the '{}' model did not run: prints are read by their codes only",
                    properties.command(),
                    properties.languages());
        }
    }

    @Override
    public boolean isOn() {
        return on;
    }

    @Override
    public String read(BufferedImage picture) {
        if (!on) {
            return "";
        }
        byte[] png = png(prepared(picture));
        Process process;
        try {
            process = new ProcessBuilder(
                            properties.command(), "stdin", "stdout", "-l", properties.languages(), "--psm", "3")
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            log.warn("Could not start the OCR: {}", e.getClass().getSimpleName());
            return "";
        }
        try {
            return output(process, png);
        } finally {
            process.destroyForcibly();
        }
    }

    private String output(Process process, byte[] png) {
        var output = new FutureTask<>(() -> process.getInputStream().readAllBytes());
        Thread.ofVirtual().start(output);
        try {
            try (OutputStream in = process.getOutputStream()) {
                in.write(png);
            }
            if (!process.waitFor(properties.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                log.warn("OCR timed out after {}", properties.timeout());
                return "";
            }
            if (process.exitValue() != 0) {
                log.warn("OCR failed with exit code {}", process.exitValue());
                return "";
            }
            return new String(output.get(OUTPUT_GRACE.toMillis(), TimeUnit.MILLISECONDS), StandardCharsets.UTF_8);
        } catch (IOException | ExecutionException | TimeoutException e) {
            log.warn("OCR failed: {}", e.getClass().getSimpleName());
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    /** Gray, light background and big enough: what Tesseract reads best. Dark mode screens are turned light. */
    static BufferedImage prepared(BufferedImage picture) {
        int scale = Math.max(picture.getWidth(), picture.getHeight()) < SMALL_SIDE ? 2 : 1;
        int width = picture.getWidth() * scale;
        int height = picture.getHeight() * scale;
        var gray = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = gray.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(picture, 0, 0, width, height, null);
        graphics.dispose();
        byte[] pixels = ((DataBufferByte) gray.getRaster().getDataBuffer()).getData();
        if (meanLight(pixels) < DARK) {
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = (byte) (255 - (pixels[i] & 0xFF));
            }
        }
        return gray;
    }

    private static double meanLight(byte[] pixels) {
        long sum = 0;
        for (byte pixel : pixels) {
            sum += pixel & 0xFF;
        }
        return pixels.length == 0 ? 255 : (double) sum / pixels.length;
    }

    private static byte[] png(BufferedImage picture) {
        try {
            var out = new ByteArrayOutputStream();
            ImageIO.write(picture, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // the program answers and has every language model asked for
    private static boolean installed(OcrProperties properties) {
        try {
            Process process = new ProcessBuilder(properties.command(), "--list-langs")
                    .redirectErrorStream(true)
                    .start();
            try {
                var output = new FutureTask<>(() -> process.getInputStream().readAllBytes());
                Thread.ofVirtual().start(output);
                if (!process.waitFor(PROBE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS) || process.exitValue() != 0) {
                    return false;
                }
                List<String> models = new String(
                                output.get(OUTPUT_GRACE.toMillis(), TimeUnit.MILLISECONDS), StandardCharsets.UTF_8)
                        .lines()
                        .map(String::strip)
                        .toList();
                return Arrays.stream(properties.languages().split("\\+")).allMatch(models::contains);
            } finally {
                process.destroyForcibly();
            }
        } catch (IOException | ExecutionException | TimeoutException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
