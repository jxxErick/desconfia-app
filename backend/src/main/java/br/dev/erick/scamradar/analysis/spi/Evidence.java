package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/**
 * Everything extracted from a submission: the text, what was recognized in it and codes read from images.
 *
 * @param ocrSpans parts of the text read from pictures by OCR, where a letter or digit may be wrong
 */
public record Evidence(String text, List<Token> tokens, List<DecodedCode> codes, List<Span> ocrSpans) {

    public Evidence {
        tokens = List.copyOf(tokens);
        codes = List.copyOf(codes);
        ocrSpans = List.copyOf(ocrSpans);
    }

    public Evidence(String text, List<Token> tokens, List<DecodedCode> codes) {
        this(text, tokens, codes, List.of());
    }

    public static Evidence empty() {
        return new Evidence("", List.of(), List.of());
    }

    public static Evidence of(String text) {
        return new Evidence(text, Tokenizer.tokenize(text), List.of());
    }

    public static Evidence of(String text, List<DecodedCode> codes) {
        return new Evidence(text, Tokenizer.tokenize(text), codes);
    }

    public static Evidence of(String text, List<DecodedCode> codes, List<Span> ocrSpans) {
        return new Evidence(text, Tokenizer.tokenize(text), codes, ocrSpans);
    }

    public List<Token> tokens(TokenKind kind) {
        return tokens.stream().filter(token -> token.kind() == kind).toList();
    }

    /** Whether any part of the span was read by OCR: such digits and letters need a second look. */
    public boolean readByOcr(Span span) {
        return ocrSpans.stream().anyMatch(ocr -> span.start() < ocr.end() && ocr.start() < span.end());
    }

    public boolean hasText() {
        return !text.isBlank();
    }

    public boolean isEmpty() {
        return text.isBlank() && codes.isEmpty();
    }
}
