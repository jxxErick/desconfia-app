package br.dev.erick.scamradar.payment.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.NumericChars;
import net.jqwik.api.constraints.StringLength;

/** Properties of the boleto math, checked on thousands of generated slips (T1.5). */
class BoletoPropertiesTest {

    private static final LocalDate FIRST_DATE = LocalDate.of(2000, 7, 3);
    private static final int DUE_DATE_WINDOW_DAYS = 17_900; // until mid 2049, inside the second factor cycle
    private static final int LAST_PROTECTED_BY_FIELDS = 32; // fields 1-3 and the general check digit

    @Property(tries = 500)
    void validSlipsAlwaysPass(
            @ForAll @StringLength(3) @NumericChars String bank,
            @ForAll @LongRange(min = 0, max = 9_999_999_999L) long cents,
            @ForAll @IntRange(min = 0, max = DUE_DATE_WINDOW_DAYS) int dueDay,
            @ForAll @StringLength(25) @NumericChars String freeField) {
        var line = slip(bank, cents, FIRST_DATE.plusDays(dueDay), freeField);

        assertThat(line.checks()).allMatch(DigitCheck::ok);
    }

    @Property(tries = 500)
    void lineAndBarsConvertBothWays(
            @ForAll @StringLength(3) @NumericChars String bank,
            @ForAll @LongRange(min = 0, max = 9_999_999_999L) long cents,
            @ForAll @IntRange(min = 0, max = DUE_DATE_WINDOW_DAYS) int dueDay,
            @ForAll @StringLength(25) @NumericChars String freeField) {
        var line = slip(bank, cents, FIRST_DATE.plusDays(dueDay), freeField);

        assertThat(BankSlipLine.fromBarcode(line.toBarcode())).isEqualTo(line);
        assertThat(line.amountInCents()).isEqualTo(cents);
    }

    /**
     * A wrong digit in fields 1 to 3 (or in the general digit) is always caught. In field 5 (due date and amount) only
     * the general digit protects, and it misses when both sums fall on the remainders that become 1.
     */
    @Property(tries = 1000)
    void aWrongDigitIsCaught(
            @ForAll @StringLength(3) @NumericChars String bank,
            @ForAll @LongRange(min = 0, max = 9_999_999_999L) long cents,
            @ForAll @IntRange(min = 0, max = DUE_DATE_WINDOW_DAYS) int dueDay,
            @ForAll @StringLength(25) @NumericChars String freeField,
            @ForAll @IntRange(min = 0, max = 46) int position,
            @ForAll @IntRange(min = 1, max = 9) int shift) {
        var line = slip(bank, cents, FIRST_DATE.plusDays(dueDay), freeField);
        char[] digits = line.digits().toCharArray();
        digits[position] = (char) ('0' + (digits[position] - '0' + shift) % 10);

        List<DigitCheck> checks = new BankSlipLine(new String(digits)).checks();
        boolean caught = checks.stream().anyMatch(check -> !check.ok());

        if (position <= LAST_PROTECTED_BY_FIELDS) {
            assertThat(caught).isTrue();
        } else {
            int originalGeneral = line.checks().get(3).expected();
            int tamperedGeneral = checks.get(3).expected();
            assertThat(caught || (originalGeneral == 1 && tamperedGeneral == 1)).isTrue();
        }
    }

    @Property(tries = 500)
    void dueDatesSurviveTheFactorRestart(
            @ForAll @IntRange(min = 0, max = DUE_DATE_WINDOW_DAYS) int dueDay,
            @ForAll @IntRange(min = -4000, max = 4000) int todayOffset) {
        var dueDate = FIRST_DATE.plusDays(dueDay);

        assertThat(DueDateFactor.resolve(DueDateFactor.of(dueDate), dueDate.plusDays(todayOffset)))
                .contains(dueDate);
    }

    @Property(tries = 500)
    void validUtilityBillsPassAndCatchAnyWrongDigit(
            @ForAll @IntRange(min = 1, max = 9) int segment,
            @ForAll @IntRange(min = 6, max = 7) int valueKind,
            @ForAll @StringLength(40) @NumericChars String rest,
            @ForAll @IntRange(min = 0, max = 47) int position,
            @ForAll @IntRange(min = 1, max = 9) int shift) {
        String withoutGeneral = "8" + segment + valueKind + rest;
        String bars = withoutGeneral.substring(0, 3) + CheckDigits.mod10(withoutGeneral) + withoutGeneral.substring(3);
        var line = UtilityLine.fromBarcode(new Barcode(bars));
        assertThat(line.checks()).allMatch(DigitCheck::ok);

        char[] digits = line.digits().toCharArray();
        if (position == 0) {
            return; // the leading 8 defines the kind of slip
        }
        digits[position] = (char) ('0' + (digits[position] - '0' + shift) % 10);

        assertThat(new UtilityLine(new String(digits)).checks()).anyMatch(check -> !check.ok());
    }

    private static BankSlipLine slip(String bank, long cents, LocalDate dueDate, String freeField) {
        String withoutCheckDigit =
                bank + "9" + "%04d".formatted(DueDateFactor.of(dueDate)) + "%010d".formatted(cents) + freeField;
        int checkDigit = CheckDigits.mod11BankSlip(withoutCheckDigit);
        return BankSlipLine.fromBarcode(
                new Barcode(withoutCheckDigit.substring(0, 4) + checkDigit + withoutCheckDigit.substring(4)));
    }
}
