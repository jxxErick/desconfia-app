package br.dev.erick.scamradar.analysis.spi;

/** A QR code or barcode read from an image or a PDF page. */
public record DecodedCode(CodeFormat format, String payload) {}
