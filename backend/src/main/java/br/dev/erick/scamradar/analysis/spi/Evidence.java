package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** Everything extracted from a submission: the text, what was recognized in it and codes read from images. */
public record Evidence(String text, List<Token> tokens, List<DecodedCode> codes) {

    public Evidence {
        tokens = List.copyOf(tokens);
        codes = List.copyOf(codes);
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

    public List<Token> tokens(TokenKind kind) {
        return tokens.stream().filter(token -> token.kind() == kind).toList();
    }

    public boolean hasText() {
        return !text.isBlank();
    }

    public boolean isEmpty() {
        return text.isBlank() && codes.isEmpty();
    }
}
