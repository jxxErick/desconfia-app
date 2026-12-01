package br.dev.erick.scamradar.payment.boleto;

public enum SlipKind {
    /** Boleto de cobrança: 47-digit line, issued by a bank. */
    BANK_SLIP,
    /** Conta de consumo ou tributo: 48-digit line starting with 8. */
    UTILITY
}
