package br.dev.erick.scamradar.payment.boleto;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Builds the boleto x-ray: math and bank directory only, no network and no AI. */
public class BoletoInspector {

    private static final Map<Character, String> UTILITY_SEGMENTS = Map.of(
            '1', "Prefeitura",
            '2', "Saneamento (água e esgoto)",
            '3', "Energia elétrica e gás",
            '4', "Telecomunicações",
            '5', "Órgão do governo",
            '6', "Carnê ou empresa identificada pelo CNPJ",
            '7', "Multa de trânsito",
            '9', "Uso exclusivo do banco");

    private static final Map<Character, String> VALUE_KINDS = Map.of(
            '6', "Valor em reais (dígitos em módulo 10)",
            '7', "Quantidade de moeda (dígitos em módulo 10)",
            '8', "Valor em reais (dígitos em módulo 11)",
            '9', "Quantidade de moeda (dígitos em módulo 11)");

    private static final List<Segment> BANK_SLIP_SEGMENTS = List.of(
            new Segment("Banco", 0, 3, SegmentRole.BANK),
            new Segment("Moeda", 3, 4, SegmentRole.CURRENCY),
            new Segment("Campo livre", 4, 9, SegmentRole.FREE_FIELD),
            new Segment("DV do campo 1", 9, 10, SegmentRole.CHECK_DIGIT),
            new Segment("Campo livre", 10, 20, SegmentRole.FREE_FIELD),
            new Segment("DV do campo 2", 20, 21, SegmentRole.CHECK_DIGIT),
            new Segment("Campo livre", 21, 31, SegmentRole.FREE_FIELD),
            new Segment("DV do campo 3", 31, 32, SegmentRole.CHECK_DIGIT),
            new Segment("DV geral", 32, 33, SegmentRole.GENERAL_CHECK_DIGIT),
            new Segment("Vencimento", 33, 37, SegmentRole.DUE_FACTOR),
            new Segment("Valor", 37, 47, SegmentRole.AMOUNT));

    private static final List<Segment> UTILITY_SEGMENT_RANGES = List.of(
            new Segment("Arrecadação", 0, 1, SegmentRole.PRODUCT),
            new Segment("Segmento", 1, 2, SegmentRole.SEGMENT),
            new Segment("Tipo de valor", 2, 3, SegmentRole.VALUE_KIND),
            new Segment("DV geral", 3, 4, SegmentRole.GENERAL_CHECK_DIGIT),
            new Segment("Valor", 4, 11, SegmentRole.AMOUNT),
            new Segment("DV do bloco 1", 11, 12, SegmentRole.CHECK_DIGIT),
            new Segment("Valor", 12, 16, SegmentRole.AMOUNT),
            new Segment("Empresa e campo livre", 16, 23, SegmentRole.FREE_FIELD),
            new Segment("DV do bloco 2", 23, 24, SegmentRole.CHECK_DIGIT),
            new Segment("Campo livre", 24, 35, SegmentRole.FREE_FIELD),
            new Segment("DV do bloco 3", 35, 36, SegmentRole.CHECK_DIGIT),
            new Segment("Campo livre", 36, 47, SegmentRole.FREE_FIELD),
            new Segment("DV do bloco 4", 47, 48, SegmentRole.CHECK_DIGIT));

    private final BankLookup banks;
    private final Clock clock;

    public BoletoInspector(BankLookup banks, Clock clock) {
        this.banks = banks;
        this.clock = clock;
    }

    public BoletoXray inspect(ParsedBoleto boleto) {
        return switch (boleto) {
            case ParsedBoleto.BankSlip slip -> bankSlip(slip.line(), slip.source());
            case ParsedBoleto.Utility utility -> utility(utility.line(), utility.source());
        };
    }

    private BoletoXray bankSlip(BankSlipLine line, Source source) {
        LocalDate today = LocalDate.now(clock);
        LocalDate dueDate = DueDateFactor.resolve(line.dueFactor(), today).orElse(null);
        List<DigitCheck> checks = line.checks();
        return new BoletoXray(
                SlipKind.BANK_SLIP,
                source,
                line.digits(),
                line.toBarcode().digits(),
                BANK_SLIP_SEGMENTS,
                line.bankCode(),
                banks.nameOf(line.bankCode()).orElse(null),
                null,
                null,
                reais(line.amountInCents()),
                dueDate,
                dueDate != null && dueDate.isBefore(today),
                checks,
                allOk(checks));
    }

    private BoletoXray utility(UtilityLine line, Source source) {
        List<DigitCheck> checks = line.checks();
        return new BoletoXray(
                SlipKind.UTILITY,
                source,
                line.digits(),
                line.toBarcode().digits(),
                UTILITY_SEGMENT_RANGES,
                null,
                null,
                UTILITY_SEGMENTS.getOrDefault(line.segment(), "Segmento desconhecido"),
                VALUE_KINDS.getOrDefault(line.valueKind(), "Tipo de valor desconhecido"),
                line.amountInReais() ? reais(line.amountInCents()) : null,
                null,
                false,
                checks,
                allOk(checks));
    }

    private static @Nullable BigDecimal reais(long cents) {
        return cents == 0 ? null : BigDecimal.valueOf(cents, 2);
    }

    private static boolean allOk(List<DigitCheck> checks) {
        return checks.stream().allMatch(DigitCheck::ok);
    }
}
