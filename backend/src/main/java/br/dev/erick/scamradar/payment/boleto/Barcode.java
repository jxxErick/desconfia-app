package br.dev.erick.scamradar.payment.boleto;

/** The 44 digits encoded in the bars (Interleaved 2 of 5). A leading 8 means a utility or tax slip. */
public record Barcode(String digits) {

    public static final int LENGTH = 44;

    public Barcode {
        Digits.require(digits, LENGTH, "barcode");
    }

    public boolean isUtility() {
        return digits.charAt(0) == '8';
    }
}
