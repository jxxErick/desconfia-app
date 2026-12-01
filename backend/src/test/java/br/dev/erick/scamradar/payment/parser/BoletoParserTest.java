package br.dev.erick.scamradar.payment.parser;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.model.BankSlipLine;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.model.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BoletoParserTest {

    @Test
    void readsAFormattedBankSlipLine() {
        var parsed = BoletoParser.parse(" 10491.44338 55119.000002 00000.000141 1 25230000093423 ");

        assertThat(parsed).get().isInstanceOf(ParsedBoleto.BankSlip.class);
        assertThat(parsed.get().source()).isEqualTo(Source.LINE);
    }

    @Test
    void readsAFormattedUtilityLine() {
        var parsed = BoletoParser.parse("83620000000-5 66780048100-0 18097565731-3 00158963608-1");

        assertThat(parsed).get().isInstanceOf(ParsedBoleto.Utility.class);
    }

    @Test
    void readsTheDigitsOfTheBars() {
        String bars = new BankSlipLine("10491443385511900000200000000141125230000093423")
                .toBarcode()
                .digits();

        var parsed = BoletoParser.parse(bars);

        assertThat(parsed).get().isInstanceOf(ParsedBoleto.BankSlip.class);
        assertThat(parsed.get().source()).isEqualTo(Source.BARCODE);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "oi mãe",
                "1234",
                "10491.44338 55119.000002 00000.000141 1 2523000009342", // 46 digits
                "936200000005667800481000180975657313001589636081", // 48 digits not starting with 8
                "10491.44338 55119.00000X 00000.000141 1 25230000093423"
            })
    void ignoresWhatIsNotABoleto(String text) {
        assertThat(BoletoParser.parse(text)).isEmpty();
    }
}
