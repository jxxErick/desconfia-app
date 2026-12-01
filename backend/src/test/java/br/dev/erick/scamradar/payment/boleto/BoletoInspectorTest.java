package br.dev.erick.scamradar.payment.boleto;

import static br.dev.erick.scamradar.payment.boleto.BoletoBuilder.aBoleto;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BoletoInspectorTest {

    private static final Clock DECEMBER_FIRST =
            Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final Map<String, String> BANKS = Map.of("341", "ITAÚ UNIBANCO S.A.", "001", "BCO DO BRASIL S.A.");

    private final BoletoInspector inspector =
            new BoletoInspector(code -> Optional.ofNullable(BANKS.get(code)), DECEMBER_FIRST);

    @Test
    void explainsAValidBankSlip() {
        var line = aBoleto()
                .bank("341")
                .amount("189.90")
                .dueDate(LocalDate.of(2026, 12, 4))
                .build();

        var xray = inspector.inspect(new ParsedBoleto.BankSlip(line, Source.LINE));

        assertThat(xray.valid()).isTrue();
        assertThat(xray.slipKind()).isEqualTo(SlipKind.BANK_SLIP);
        assertThat(xray.bankCode()).isEqualTo("341");
        assertThat(xray.bankName()).isEqualTo("ITAÚ UNIBANCO S.A.");
        assertThat(xray.amount()).isEqualByComparingTo(new BigDecimal("189.90"));
        assertThat(xray.dueDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(xray.overdue()).isFalse();
        assertThat(xray.segments())
                .hasSize(11)
                .first()
                .extracting(Segment::role)
                .isEqualTo(SegmentRole.BANK);
        assertThat(xray.checks()).hasSize(4);
    }

    @Test
    void marksOverdueSlips() {
        var line = aBoleto().dueDate(LocalDate.of(2026, 11, 10)).build();

        assertThat(inspector
                        .inspect(new ParsedBoleto.BankSlip(line, Source.LINE))
                        .overdue())
                .isTrue();
    }

    @Test
    void leavesUnknownBanksWithoutAName() {
        var line = aBoleto().bank("999").build();

        assertThat(inspector
                        .inspect(new ParsedBoleto.BankSlip(line, Source.LINE))
                        .bankName())
                .isNull();
    }

    @Test
    void zeroAmountMeansThePayerTypesTheValue() {
        var line = aBoleto().amount("0.00").noDueDate().build();

        var xray = inspector.inspect(new ParsedBoleto.BankSlip(line, Source.LINE));

        assertThat(xray.amount()).isNull();
        assertThat(xray.dueDate()).isNull();
        assertThat(xray.overdue()).isFalse();
    }

    @Test
    void reportsBrokenCheckDigits() {
        String digits = aBoleto().build().digits();
        String broken = digits.substring(0, 9) + (digits.charAt(9) == '0' ? '1' : '0') + digits.substring(10);

        var xray = inspector.inspect(new ParsedBoleto.BankSlip(new BankSlipLine(broken), Source.LINE));

        assertThat(xray.valid()).isFalse();
        assertThat(xray.checks())
                .filteredOn(check -> !check.ok())
                .extracting(DigitCheck::label)
                .containsExactly("Campo 1");
    }

    @Test
    void explainsAUtilityBill() {
        var line = new UtilityLine("836200000005667800481000180975657313001589636081");

        var xray = inspector.inspect(new ParsedBoleto.Utility(line, Source.LINE));

        assertThat(xray.valid()).isTrue();
        assertThat(xray.slipKind()).isEqualTo(SlipKind.UTILITY);
        assertThat(xray.utilitySegment()).isEqualTo("Energia elétrica e gás");
        assertThat(xray.valueKind()).contains("módulo 10");
        assertThat(xray.amount()).isEqualByComparingTo(new BigDecimal("66.78"));
        assertThat(xray.bankCode()).isNull();
        assertThat(xray.segments()).hasSize(13);
        assertThat(xray.checks()).hasSize(5);
    }
}
