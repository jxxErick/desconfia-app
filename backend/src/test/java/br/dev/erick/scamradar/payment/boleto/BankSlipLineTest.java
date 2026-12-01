package br.dev.erick.scamradar.payment.boleto;

import static br.dev.erick.scamradar.payment.boleto.BoletoBuilder.aBoleto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BankSlipLineTest {

    /** A Caixa line (R$ 934,23) whose four check digits were also worked out by hand. */
    private static final String CAIXA = "10491443385511900000200000000141125230000093423";

    @Test
    void acceptsAValidLine() {
        var line = new BankSlipLine(CAIXA);

        assertThat(line.checks()).allMatch(DigitCheck::ok);
        assertThat(line.bankCode()).isEqualTo("104");
        assertThat(line.currencyCode()).isEqualTo('9');
        assertThat(line.dueFactor()).isEqualTo(2523);
        assertThat(line.amountInCents()).isEqualTo(93_423);
    }

    @Test
    void convertsToTheBarcodeAndBack() {
        var line = new BankSlipLine(CAIXA);

        var barcode = line.toBarcode();

        assertThat(barcode.digits()).hasSize(44).startsWith("10491").contains("2523" + "0000093423");
        assertThat(BankSlipLine.fromBarcode(barcode)).isEqualTo(line);
    }

    @Test
    void flagsTheFieldWithAWrongCheckDigit() {
        char[] digits = CAIXA.toCharArray();
        digits[12] = digits[12] == '9' ? '0' : (char) (digits[12] + 1); // inside field 2

        var checks = new BankSlipLine(new String(digits)).checks();

        assertThat(checks)
                .filteredOn(check -> !check.ok())
                .extracting(DigitCheck::label)
                .contains("Campo 2", "Dígito geral do código de barras");
    }

    @Test
    void catchesAnAmountTamperedInTheLine() {
        String original = aBoleto().amount("150.00").build().digits();
        String tampered = original.substring(0, 37) + "0000016000"; // R$ 160,00

        var checks = new BankSlipLine(tampered).checks();

        assertThat(checks)
                .filteredOn(check -> !check.ok())
                .extracting(DigitCheck::label)
                .containsExactly("Dígito geral do código de barras");
    }

    /**
     * The general check digit turns remainders 10 and 11 into 1, so some amount changes slip through. That is why the
     * amount is also compared with the one quoted in the message and with the bars of the PDF.
     */
    @Test
    void cannotCatchEveryAmountChangeAlone() {
        String original = aBoleto().amount("150.00").build().digits();
        String tampered = original.substring(0, 37) + "0000015900"; // R$ 159,00

        assertThat(new BankSlipLine(tampered).checks()).allMatch(DigitCheck::ok);
    }

    @Test
    void refusesWrongLengths() {
        assertThatThrownBy(() -> new BankSlipLine("123")).isInstanceOf(IllegalArgumentException.class);
    }
}
