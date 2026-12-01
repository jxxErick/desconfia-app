package br.dev.erick.scamradar.analysis.spi;

public enum TokenKind {
    URL,
    PHONE,
    EMAIL,
    /** Long digit runs: boleto lines, barcodes, CPF/CNPJ. */
    DIGITS,
    MONEY
}
