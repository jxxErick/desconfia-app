package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/**
 * Text and codes one extractor pulled out of a submission.
 *
 * @param readByOcr the text was read from pictures by OCR, so a letter or digit may be wrong
 */
public record Extraction(String text, List<DecodedCode> codes, boolean readByOcr) {

    public Extraction {
        codes = List.copyOf(codes);
    }

    public Extraction(String text, List<DecodedCode> codes) {
        this(text, codes, false);
    }

    public static Extraction text(String text) {
        return new Extraction(text, List.of());
    }

    public static Extraction ocr(String text) {
        return new Extraction(text, List.of(), true);
    }
}
