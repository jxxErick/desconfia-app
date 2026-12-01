package br.dev.erick.scamradar.payment.model;

import java.util.regex.Pattern;

/** CPF and CNPJ check digits, including the alphanumeric CNPJ (letters in the first 12 positions since 2026). */
public final class TaxIds {

    private static final Pattern CPF = Pattern.compile("[0-9]{11}");
    private static final Pattern CNPJ = Pattern.compile("[0-9A-Z]{12}[0-9]{2}");

    private TaxIds() {}

    public static boolean isCpf(String value) {
        if (!CPF.matcher(value).matches() || allSame(value)) {
            return false;
        }
        return cpfDigit(value, 9) == value.charAt(9) - '0' && cpfDigit(value, 10) == value.charAt(10) - '0';
    }

    public static boolean isCnpj(String value) {
        if (!CNPJ.matcher(value).matches() || allSame(value)) {
            return false;
        }
        return cnpjDigit(value, 12) == value.charAt(12) - '0' && cnpjDigit(value, 13) == value.charAt(13) - '0';
    }

    private static int cpfDigit(String value, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += (value.charAt(i) - '0') * (length + 1 - i);
        }
        return mod11(sum);
    }

    // weights 2..9 from the right; a character is worth its ASCII code minus 48 ('A' = 17)
    private static int cnpjDigit(String value, int length) {
        int sum = 0;
        int weight = 2;
        for (int i = length - 1; i >= 0; i--) {
            sum += (value.charAt(i) - '0') * weight;
            weight = weight == 9 ? 2 : weight + 1;
        }
        return mod11(sum);
    }

    private static int mod11(int sum) {
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static boolean allSame(String value) {
        return value.chars().distinct().count() == 1;
    }
}
