package br.dev.erick.scamradar.payment.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UtilityLineTest {

    /** A real electricity bill line used in public boleto parsers' docs (R$ 66,78, module 10). */
    private static final String ENERGY = "836200000005667800481000180975657313001589636081";

    @Test
    void acceptsARealElectricityBill() {
        var line = new UtilityLine(ENERGY);

        assertThat(line.checks()).allMatch(DigitCheck::ok);
        assertThat(line.segment()).isEqualTo('3');
        assertThat(line.usesModule11()).isFalse();
        assertThat(line.amountInReais()).isTrue();
        assertThat(line.amountInCents()).isEqualTo(6_678);
    }

    @Test
    void convertsToTheBarcodeAndBack() {
        var line = new UtilityLine(ENERGY);

        assertThat(UtilityLine.fromBarcode(line.toBarcode())).isEqualTo(line);
    }

    @Test
    void usesModule11WhenTheValueKindSaysSo() {
        String bars = "8" + "5" + "8" + "0" + "00000012345" + "1234" + "1234567890123456789012345";
        var withoutGeneral = bars.substring(0, 3) + bars.substring(4);
        var valid = bars.substring(0, 3) + CheckDigits.mod11Utility(withoutGeneral) + bars.substring(4);

        var line = UtilityLine.fromBarcode(new Barcode(valid));

        assertThat(line.usesModule11()).isTrue();
        assertThat(line.checks()).allMatch(DigitCheck::ok);
        assertThat(line.amountInCents()).isEqualTo(12_345);
    }

    @Test
    void flagsATamperedBlock() {
        String tampered = ENERGY.substring(0, 13) + (ENERGY.charAt(13) == '9' ? '0' : '9') + ENERGY.substring(14);

        var failed = new UtilityLine(tampered)
                .checks().stream().filter(check -> !check.ok()).map(DigitCheck::label);

        assertThat(failed).contains("Bloco 2");
    }

    @Test
    void currencyQuantitySlipsCarryNoAmountInReais() {
        String withoutGeneral = "837" + "00000012345" + "1234" + "1234567890123456789012345";
        String bars = withoutGeneral.substring(0, 3) + CheckDigits.mod10(withoutGeneral) + withoutGeneral.substring(3);

        var line = UtilityLine.fromBarcode(new Barcode(bars));

        assertThat(line.amountInReais()).isFalse();
        assertThat(line.checks()).allMatch(DigitCheck::ok);
    }

    @Test
    void mustStartWithEight() {
        assertThatThrownBy(() -> new UtilityLine("9" + ENERGY.substring(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
