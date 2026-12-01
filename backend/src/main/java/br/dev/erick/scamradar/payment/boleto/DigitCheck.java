package br.dev.erick.scamradar.payment.boleto;

/** One check digit of the line: where it is, what it should be and what was typed. */
public record DigitCheck(String label, int start, int end, int expected, int found, boolean ok) {

    static DigitCheck of(String label, int start, int end, int expected, int found) {
        return new DigitCheck(label, start, end, expected, found, expected == found);
    }
}
