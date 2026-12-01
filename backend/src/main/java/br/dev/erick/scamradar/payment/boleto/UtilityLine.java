package br.dev.erick.scamradar.payment.boleto;

import java.util.ArrayList;
import java.util.List;

/**
 * The 48-digit line of a utility or tax slip (concessionária / tributo): four blocks of 11 digits, each followed by its
 * check digit. Digit 2 is the segment and digit 3 tells the value kind and the check digit module.
 */
public record UtilityLine(String digits) {

    public static final int LENGTH = 48;
    private static final int BLOCK = 11;

    public UtilityLine {
        Digits.require(digits, LENGTH, "utility line");
        if (digits.charAt(0) != '8') {
            throw new IllegalArgumentException("utility lines start with 8");
        }
    }

    public static UtilityLine fromBarcode(Barcode barcode) {
        String bars = barcode.digits();
        boolean module11 = usesModule11(bars.charAt(2));
        var line = new StringBuilder(LENGTH);
        for (int block = 0; block < 4; block++) {
            String part = bars.substring(block * BLOCK, (block + 1) * BLOCK);
            line.append(part).append(checkDigit(part, module11));
        }
        return new UtilityLine(line.toString());
    }

    public char segment() {
        return digits.charAt(1);
    }

    public char valueKind() {
        return digits.charAt(2);
    }

    /** Value kinds 6 and 8 carry an amount in reais; 7 and 9 carry a currency quantity (index). */
    public boolean amountInReais() {
        return valueKind() == '6' || valueKind() == '8';
    }

    public boolean usesModule11() {
        return usesModule11(valueKind());
    }

    public long amountInCents() {
        return Long.parseLong(toBarcode().digits().substring(4, 15));
    }

    public Barcode toBarcode() {
        var bars = new StringBuilder(Barcode.LENGTH);
        for (int block = 0; block < 4; block++) {
            int start = block * (BLOCK + 1);
            bars.append(digits, start, start + BLOCK);
        }
        return new Barcode(bars.toString());
    }

    public List<DigitCheck> checks() {
        boolean module11 = usesModule11();
        var checks = new ArrayList<DigitCheck>(5);
        for (int block = 0; block < 4; block++) {
            int start = block * (BLOCK + 1);
            String part = digits.substring(start, start + BLOCK);
            checks.add(DigitCheck.of(
                    "Bloco " + (block + 1),
                    start,
                    start + BLOCK + 1,
                    checkDigit(part, module11),
                    Digits.at(digits, start + BLOCK)));
        }
        String bars = toBarcode().digits();
        String withoutGeneral = bars.substring(0, 3) + bars.substring(4);
        checks.add(DigitCheck.of(
                "Dígito geral do código de barras", 3, 4, checkDigit(withoutGeneral, module11), Digits.at(digits, 3)));
        return List.copyOf(checks);
    }

    private static boolean usesModule11(char valueKind) {
        return valueKind == '8' || valueKind == '9';
    }

    private static int checkDigit(String digits, boolean module11) {
        return module11 ? CheckDigits.mod11Utility(digits) : CheckDigits.mod10(digits);
    }
}
