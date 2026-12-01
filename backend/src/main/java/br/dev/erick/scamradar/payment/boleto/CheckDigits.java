package br.dev.erick.scamradar.payment.boleto;

/** FEBRABAN check digit math used by bank slips and utility/tax slips. */
public final class CheckDigits {

    private CheckDigits() {}

    /** Module 10: weights 2, 1, 2, 1... from the right; two-digit products add their digits. */
    public static int mod10(CharSequence digits) {
        int sum = 0;
        int weight = 2;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int product = digitAt(digits, i) * weight;
            sum += product > 9 ? product - 9 : product;
            weight = weight == 2 ? 1 : 2;
        }
        return (10 - sum % 10) % 10;
    }

    /** Module 11 of the bank slip barcode: weights 2 to 9 from the right; results 10 and 11 become 1. */
    public static int mod11BankSlip(CharSequence digits) {
        int result = 11 - weightedSum(digits) % 11;
        return result >= 10 ? 1 : result;
    }

    /** Module 11 of utility and tax slips: remainders 0 and 1 give 0. */
    public static int mod11Utility(CharSequence digits) {
        int remainder = weightedSum(digits) % 11;
        return remainder <= 1 ? 0 : 11 - remainder;
    }

    private static int weightedSum(CharSequence digits) {
        int sum = 0;
        int weight = 2;
        for (int i = digits.length() - 1; i >= 0; i--) {
            sum += digitAt(digits, i) * weight;
            weight = weight == 9 ? 2 : weight + 1;
        }
        return sum;
    }

    private static int digitAt(CharSequence digits, int index) {
        char c = digits.charAt(index);
        if (c < '0' || c > '9') {
            throw new IllegalArgumentException("not a digit at " + index);
        }
        return c - '0';
    }
}
