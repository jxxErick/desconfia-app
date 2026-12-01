package br.dev.erick.scamradar.payment.model;

import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.parser.BrCodeParser;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.CharRange;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.NumericChars;
import net.jqwik.api.constraints.StringLength;

/** Properties of the Pix code and the tax ids (T1.5). */
class PixPropertiesTest {

    @Property(tries = 500)
    void generatedCodesReadBackExactly(
            @ForAll @StringLength(min = 1, max = 25) @AlphaChars String name,
            @ForAll @StringLength(min = 1, max = 15) @AlphaChars String city,
            @ForAll @LongRange(min = 1, max = 99_999_999) long cents) {
        String amount = "%d.%02d".formatted(cents / 100, cents % 100);
        String code = aPixCode().receiver(name, city).amount(amount).build();

        var parsed = BrCodeParser.parse(code);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().crcValid()).isTrue();
        assertThat(parsed.get().receiverName()).isEqualTo(name);
        assertThat(parsed.get().receiverCity()).isEqualTo(city);
        assertThat(parsed.get().amount()).isEqualTo(amount);
    }

    /** Any single character changed before the CRC breaks either the structure or the CRC. */
    @Property(tries = 1000)
    void anyChangedCharacterIsCaught(
            @ForAll @StringLength(min = 1, max = 25) @AlphaChars String name,
            @ForAll @IntRange(min = 0, max = 500) int positionSeed,
            @ForAll @CharRange(from = '!', to = '~') char replacement) {
        String code = aPixCode().receiver(name, "SAO PAULO").amount("10.00").build();
        int position = positionSeed % (code.length() - 4);
        if (code.charAt(position) == replacement) {
            return;
        }
        String tampered = code.substring(0, position) + replacement + code.substring(position + 1);

        var parsed = BrCodeParser.parse(tampered);

        assertThat(parsed.isEmpty() || !parsed.get().crcValid()).isTrue();
    }

    @Property(tries = 500)
    void generatedCpfsAreValid(@ForAll @StringLength(9) @NumericChars String base) {
        String cpf = withCpfDigits(base);

        assertThat(TaxIds.isCpf(cpf) || cpf.chars().distinct().count() == 1).isTrue();
    }

    @Property(tries = 500)
    void generatedAlphanumericCnpjsAreValid(
            @ForAll @StringLength(12) @CharRange(from = '0', to = '9') @CharRange(from = 'A', to = 'Z') String base) {
        String cnpj = withCnpjDigits(base);

        assertThat(TaxIds.isCnpj(cnpj) || cnpj.chars().distinct().count() == 1).isTrue();
    }

    private static String withCpfDigits(String base) {
        String first = base + cpfDigit(base);
        return first + cpfDigit(first);
    }

    private static int cpfDigit(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            sum += (digits.charAt(i) - '0') * (digits.length() + 1 - i);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static String withCnpjDigits(String base) {
        String first = base + cnpjDigit(base);
        return first + cnpjDigit(first);
    }

    private static int cnpjDigit(String value) {
        int sum = 0;
        int weight = 2;
        for (int i = value.length() - 1; i >= 0; i--) {
            sum += (value.charAt(i) - '0') * weight;
            weight = weight == 9 ? 2 : weight + 1;
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }
}
