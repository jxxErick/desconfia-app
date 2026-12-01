package br.dev.erick.scamradar.payment.boleto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CheckDigitsTest {

    @ParameterizedTest(name = "mod10({0}) = {1}")
    @CsvSource({"104914433, 8", "5511900000, 2", "0000000014, 1", "83620000000, 5", "66780048100, 0", "0, 0"})
    void computesModule10(String digits, int expected) {
        assertThat(CheckDigits.mod10(digits)).isEqualTo(expected);
    }

    @Test
    void bankSlipModule11TurnsTenAndElevenIntoOne() {
        // 11 - (sum % 11) = 11 when the sum is a multiple of 11 ("0" -> sum 0)
        assertThat(CheckDigits.mod11BankSlip("0")).isEqualTo(1);
        // "5" -> 5 * 2 = 10 -> 11 - 10 = 1
        assertThat(CheckDigits.mod11BankSlip("5")).isEqualTo(1);
        // "1" -> 2 -> 11 - 2 = 9
        assertThat(CheckDigits.mod11BankSlip("1")).isEqualTo(9);
    }

    @Test
    void utilityModule11TurnsRemaindersZeroAndOneIntoZero() {
        assertThat(CheckDigits.mod11Utility("0")).isZero();
        // "6" -> 12 % 11 = 1 -> 0
        assertThat(CheckDigits.mod11Utility("6")).isZero();
        // "5" -> 10 % 11 = 10 -> 1
        assertThat(CheckDigits.mod11Utility("5")).isEqualTo(1);
        // "1" -> 2 -> 9
        assertThat(CheckDigits.mod11Utility("1")).isEqualTo(9);
    }

    @Test
    void weightsCycleFromTwoToNine() {
        // 8 digits of 1 -> 2+3+4+5+6+7+8+9 = 44 -> 44 % 11 = 0 -> bank slip gives 1, utility gives 0
        assertThat(CheckDigits.mod11BankSlip("11111111")).isEqualTo(1);
        // 9 digits of 1 -> 44 + 2 = 46 -> 46 % 11 = 2 -> 9
        assertThat(CheckDigits.mod11Utility("111111111")).isEqualTo(9);
    }

    @Test
    void refusesNonDigits() {
        assertThatThrownBy(() -> CheckDigits.mod10("12a4")).isInstanceOf(IllegalArgumentException.class);
    }
}
