package br.dev.erick.scamradar.analysis.spi;

/** A range [start, end) of the analyzed text, so the front can highlight it. */
public record Span(int start, int end) {

    public Span {
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("invalid span " + start + ".." + end);
        }
    }

    public boolean fitsIn(String text) {
        return end <= text.length();
    }
}
