package br.dev.erick.scamradar.payment.service;

import static br.dev.erick.scamradar.payment.model.BoletoBuilder.aBoleto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.dev.erick.scamradar.payment.model.BankSlipLine;
import br.dev.erick.scamradar.payment.model.DigitCheck;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.model.Segment;
import br.dev.erick.scamradar.payment.model.SegmentRole;
import br.dev.erick.scamradar.payment.model.SlipKind;
import br.dev.erick.scamradar.payment.model.Source;
import br.dev.erick.scamradar.shared.config.FileProperties;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BoletoServiceTest {

    private static final Clock DECEMBER_FIRST =
            Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @TempDir
    Path folder;

    private BoletoService service;

    @BeforeEach
    void setUp() {
        var banks = new BankService(new FileStorageService(new FileProperties(folder.toString())));
        service = new BoletoService(banks, DECEMBER_FIRST);
    }

    @Test
    void explainsAValidBankSlip() {
        var line = aBoleto()
                .bank("341")
                .amount("189.90")
                .dueDate(LocalDate.of(2026, 12, 4))
                .build();

        var xray = service.inspect(new ParsedBoleto.BankSlip(line, Source.LINE));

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
    void readsWhatTheUserPasted() {
        var xray = service.inspect("10491.44338 55119.000002 00000.000141 1 25230000093423");

        assertThat(xray.bankName()).isEqualTo("CAIXA ECONOMICA FEDERAL");
        assertThat(xray.amount()).isEqualByComparingTo(new BigDecimal("934.23"));
    }

    @Test
    void explainsWhatIsNotABoleto() {
        assertThatThrownBy(() -> service.inspect("oi mãe"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("47 números");
    }

    @Test
    void marksOverdueSlips() {
        var line = aBoleto().dueDate(LocalDate.of(2026, 11, 10)).build();

        assertThat(service.inspect(new ParsedBoleto.BankSlip(line, Source.LINE)).overdue())
                .isTrue();
    }

    @Test
    void leavesUnknownBanksWithoutAName() {
        var line = aBoleto().bank("999").build();

        assertThat(service.inspect(new ParsedBoleto.BankSlip(line, Source.LINE)).bankName())
                .isNull();
    }

    @Test
    void zeroAmountMeansThePayerTypesTheValue() {
        var line = aBoleto().amount("0.00").noDueDate().build();

        var xray = service.inspect(new ParsedBoleto.BankSlip(line, Source.LINE));

        assertThat(xray.amount()).isNull();
        assertThat(xray.dueDate()).isNull();
        assertThat(xray.overdue()).isFalse();
    }

    @Test
    void reportsBrokenCheckDigits() {
        String digits = aBoleto().build().digits();
        String broken = digits.substring(0, 9) + (digits.charAt(9) == '0' ? '1' : '0') + digits.substring(10);

        var xray = service.inspect(new ParsedBoleto.BankSlip(new BankSlipLine(broken), Source.LINE));

        assertThat(xray.valid()).isFalse();
        assertThat(xray.checks())
                .filteredOn(check -> !check.ok())
                .extracting(DigitCheck::label)
                .containsExactly("Campo 1");
    }

    @Test
    void explainsAUtilityBill() {
        var xray = service.inspect("836200000005667800481000180975657313001589636081");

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
