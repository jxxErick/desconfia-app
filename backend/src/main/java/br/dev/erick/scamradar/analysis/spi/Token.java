package br.dev.erick.scamradar.analysis.spi;

/** Something recognizable inside the text; {@code value} is normalized (digits only, lowercase URL...). */
public record Token(TokenKind kind, String value, Span span) {}
