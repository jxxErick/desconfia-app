package br.dev.erick.scamradar.payment.boleto;

import java.util.List;

/**
 * The 47-digit "linha digitável" of a bank slip (boleto de cobrança):
 * {@code AAABC.CCCCX DDDDD.DDDDDY EEEEE.EEEEEZ K UUUUVVVVVVVVVV}.
 */
public record BankSlipLine(String digits) {

    public static final int LENGTH = 47;

    public BankSlipLine {
        Digits.require(digits, LENGTH, "bank slip line");
    }

    public static BankSlipLine fromBarcode(Barcode barcode) {
        String bars = barcode.digits();
        String field1 = bars.substring(0, 4) + bars.substring(19, 24);
        String field2 = bars.substring(24, 34);
        String field3 = bars.substring(34, 44);
        return new BankSlipLine(field1
                + CheckDigits.mod10(field1)
                + field2
                + CheckDigits.mod10(field2)
                + field3
                + CheckDigits.mod10(field3)
                + bars.charAt(4)
                + bars.substring(5, 19));
    }

    public String bankCode() {
        return digits.substring(0, 3);
    }

    public char currencyCode() {
        return digits.charAt(3);
    }

    public int dueFactor() {
        return Integer.parseInt(digits.substring(33, 37));
    }

    public long amountInCents() {
        return Long.parseLong(digits.substring(37, 47));
    }

    public String freeField() {
        return digits.substring(4, 9) + digits.substring(10, 20) + digits.substring(21, 31);
    }

    public Barcode toBarcode() {
        return new Barcode(digits.substring(0, 4) + digits.charAt(32) + digits.substring(33, 47) + freeField());
    }

    public List<DigitCheck> checks() {
        String bars = toBarcode().digits();
        return List.of(
                DigitCheck.of("Campo 1", 0, 10, CheckDigits.mod10(digits.substring(0, 9)), Digits.at(digits, 9)),
                DigitCheck.of("Campo 2", 10, 21, CheckDigits.mod10(digits.substring(10, 20)), Digits.at(digits, 20)),
                DigitCheck.of("Campo 3", 21, 32, CheckDigits.mod10(digits.substring(21, 31)), Digits.at(digits, 31)),
                DigitCheck.of(
                        "Dígito geral do código de barras",
                        32,
                        33,
                        CheckDigits.mod11BankSlip(bars.substring(0, 4) + bars.substring(5)),
                        Digits.at(digits, 32)));
    }
}
