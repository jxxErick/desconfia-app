package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** Text and codes one extractor pulled out of a submission. */
public record Extraction(String text, List<DecodedCode> codes) {

    public Extraction {
        codes = List.copyOf(codes);
    }

    public static Extraction text(String text) {
        return new Extraction(text, List.of());
    }
}
