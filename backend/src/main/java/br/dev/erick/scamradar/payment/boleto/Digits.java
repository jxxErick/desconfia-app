package br.dev.erick.scamradar.payment.boleto;

import java.util.regex.Pattern;

/** Small helpers for strings that must be digits only. */
final class Digits {

    private static final Pattern ONLY_DIGITS = Pattern.compile("[0-9]+");

    private Digits() {}

    static String require(String value, int length, String what) {
        if (value.length() != length || !ONLY_DIGITS.matcher(value).matches()) {
            throw new IllegalArgumentException(what + " must have " + length + " digits");
        }
        return value;
    }

    static int at(String digits, int index) {
        return digits.charAt(index) - '0';
    }
}
