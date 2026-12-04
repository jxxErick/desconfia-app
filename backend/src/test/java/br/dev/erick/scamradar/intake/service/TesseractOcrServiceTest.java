package br.dev.erick.scamradar.intake.service;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.intake.config.OcrProperties;
import br.dev.erick.scamradar.testing.TestFiles;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

/**
 * The Tesseract reader (RF05). Reading tests need the program with the Portuguese model, as in the API image and in
 * CI; without it they are skipped and the reader turns itself off.
 */
class TesseractOcrServiceTest {

    private static final OcrProperties ON = new OcrProperties(true, "tesseract", "por", Duration.ofSeconds(30));
    private static final String ITAU_LINE = "34191.79001 01043.510047 79102.015009 1 16500000015000";

    static boolean tesseractInstalled() {
        return new TesseractOcrService(ON).isOn();
    }

    @Test
    @EnabledIf("tesseractInstalled")
    void readsTheTextAndTheBoletoLineOfAPrint() {
        var print = TestFiles.print(false, "Oi mãe, troquei de número", "Pague o boleto até amanhã:", ITAU_LINE);

        String text = new TesseractOcrService(ON).read(print);

        assertThat(text).contains("troquei", "número", "boleto");
        assertThat(text.replaceAll("\\D", "")).contains(ITAU_LINE.replaceAll("\\D", ""));
    }

    @Test
    @EnabledIf("tesseractInstalled")
    void readsAPrintInDarkMode() {
        var print = TestFiles.print(true, "Oi mãe, troquei de número", "Salva esse aqui");

        assertThat(new TesseractOcrService(ON).read(print)).contains("troquei", "Salva");
    }

    @Test
    void turnsItselfOffWhenTheProgramIsMissing() {
        var ocr = new TesseractOcrService(new OcrProperties(true, "no-such-ocr-program", "por", Duration.ofSeconds(5)));

        assertThat(ocr.isOn()).isFalse();
        assertThat(ocr.read(TestFiles.blank(10, 10))).isEmpty();
    }

    @Test
    void staysOffWhenTurnedOff() {
        assertThat(new TesseractOcrService(new OcrProperties(false, "tesseract", "por", Duration.ofSeconds(5))).isOn())
                .isFalse();
    }

    @Test
    void turnsDarkScreensLightAndSmallPicturesBig() {
        var dark = solid(400, 300, Color.BLACK);
        var light = solid(1200, 900, Color.WHITE);

        var preparedDark = TesseractOcrService.prepared(dark);
        var preparedLight = TesseractOcrService.prepared(light);

        assertThat(preparedDark.getWidth()).isEqualTo(800);
        assertThat(preparedDark.getRaster().getSample(10, 10, 0)).isEqualTo(255);
        assertThat(preparedLight.getWidth()).isEqualTo(1200);
        assertThat(preparedLight.getRaster().getSample(10, 10, 0)).isEqualTo(255);
    }

    @Test
    void seeThroughPicturesGetAWhiteBackground() {
        var clear = new BufferedImage(1200, 100, BufferedImage.TYPE_INT_ARGB);

        assertThat(TesseractOcrService.prepared(clear).getRaster().getSample(5, 5, 0))
                .isEqualTo(255);
    }

    private static BufferedImage solid(int width, int height, Color color) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(color);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }
}
