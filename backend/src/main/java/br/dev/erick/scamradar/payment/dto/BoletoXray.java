package br.dev.erick.scamradar.payment.dto;

import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.payment.model.DigitCheck;
import br.dev.erick.scamradar.payment.model.Segment;
import br.dev.erick.scamradar.payment.model.SlipKind;
import br.dev.erick.scamradar.payment.model.Source;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Everything the front needs to draw the boleto x-ray (RF15, RF16): the line split in colored segments, what each part
 * means and whether the check digits add up.
 *
 * @param bankCode bank slips only
 * @param bankName from the Central Bank directory, when the code is known
 * @param utilitySegment utility slips only (e.g. "Energia elétrica e gás")
 * @param valueKind utility slips only: reais or a currency quantity, and the check digit module
 * @param amount empty when the payer types the value (zeros in the line) or for currency quantities
 * @param dueDate bank slips only; empty for factor 0000
 * @param barsConfirmed the bars read from a print or PDF say the same as this line (RF17)
 */
public record BoletoXray(
        SlipKind slipKind,
        Source source,
        String line,
        String barcode,
        List<Segment> segments,
        @Nullable String bankCode,
        @Nullable String bankName,
        @Nullable String utilitySegment,
        @Nullable String valueKind,
        @Nullable BigDecimal amount,
        @Nullable LocalDate dueDate,
        boolean overdue,
        List<DigitCheck> checks,
        boolean valid,
        boolean barsConfirmed)
        implements Finding {

    public static final String KIND = "BOLETO";

    @Override
    public String kind() {
        return KIND;
    }
}
