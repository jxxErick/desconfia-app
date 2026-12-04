package br.dev.erick.scamradar.intake.service;

import java.awt.image.BufferedImage;

/**
 * Reads the text of a picture (RF05). Small on purpose: Tesseract today, and another reader (Claude's vision) can take
 * its place without touching the extractors.
 */
public interface OcrProvider {

    /** Off, or the reader is missing: pictures are still analyzed by their QR codes and bars. */
    boolean isOn();

    /** The text of the picture as read; empty when nothing could be read. */
    String read(BufferedImage picture);
}
