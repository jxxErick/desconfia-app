package br.dev.erick.scamradar.payment.boleto;

/** What a piece of the line means; the front colors the blocks by role. */
public enum SegmentRole {
    BANK,
    CURRENCY,
    FREE_FIELD,
    CHECK_DIGIT,
    GENERAL_CHECK_DIGIT,
    DUE_FACTOR,
    AMOUNT,
    PRODUCT,
    SEGMENT,
    VALUE_KIND
}
