package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.payment.detector.PaymentEvidence.FoundBoleto;
import br.dev.erick.scamradar.payment.model.Barcode;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.parser.BoletoParser;
import br.dev.erick.scamradar.payment.service.BankService;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * The number written on the boleto and its bars are two different boletos: someone edited one of them so the money
 * goes elsewhere (RF17). Only written lines and bars whose check digits add up are compared, so a typo or a misread
 * never accuses a real boleto; the check digit detector speaks for those.
 */
@Component
public class BoletoBarcodeMismatchDetector implements SignalDetector {

    static final String CODE = "BOLETO_BARCODE_MISMATCH";

    private final BankService banks;

    public BoletoBarcodeMismatchDetector(BankService banks) {
        this.banks = banks;
    }

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !PaymentEvidence.boletoBars(evidence).isEmpty()
                && !PaymentEvidence.writtenBoletos(evidence).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        List<FoundBoleto> written = PaymentEvidence.writtenBoletos(evidence).stream()
                .filter(found -> found.boleto().addsUp())
                .toList();
        if (written.isEmpty()) {
            return Detection.nothing();
        }
        for (Barcode bar : PaymentEvidence.boletoBars(evidence)) {
            if (written.stream().noneMatch(found -> found.boleto().barcode().equals(bar))) {
                ParsedBoleto read = BoletoParser.fromBarcode(bar);
                return Detection.of(signal(closest(written, read), read));
            }
        }
        return Detection.nothing();
    }

    private static FoundBoleto closest(List<FoundBoleto> written, ParsedBoleto read) {
        return written.stream()
                .filter(found -> found.boleto().getClass() == read.getClass())
                .findFirst()
                .orElse(written.getFirst());
    }

    private Signal signal(FoundBoleto written, ParsedBoleto read) {
        List<String> differences = differences(written.boleto(), read);
        String what = differences.isEmpty() ? "" : ": " + String.join("; ", differences);
        return new Signal(
                CODE,
                Severity.CRITICAL,
                0.95,
                "O número do boleto não bate com as barras",
                "A linha digitável e o código de barras deveriam ser o mesmo boleto, mas não são" + what
                        + ". Isso acontece quando alguém altera o boleto para desviar o pagamento."
                        + " Não pague; peça a segunda via no site ou no app oficial de quem cobra.",
                written.span(),
                ScamType.BOLETO_FRAUD);
    }

    private List<String> differences(ParsedBoleto written, ParsedBoleto read) {
        var differences = new ArrayList<String>();
        if (written instanceof ParsedBoleto.BankSlip line && read instanceof ParsedBoleto.BankSlip bars) {
            String lineBank = line.line().bankCode();
            String barsBank = bars.line().bankCode();
            if (!lineBank.equals(barsBank)) {
                differences.add("no número o banco é " + bank(lineBank) + ", nas barras é " + bank(barsBank));
            }
            addAmount(differences, line.line().amountInCents(), bars.line().amountInCents());
            if (!line.line().freeField().equals(bars.line().freeField())) {
                differences.add("os dados de quem recebe são outros");
            }
        } else if (written instanceof ParsedBoleto.Utility line && read instanceof ParsedBoleto.Utility bars) {
            addAmount(differences, line.line().amountInCents(), bars.line().amountInCents());
        }
        return differences;
    }

    private String bank(String code) {
        return code + " (" + banks.nameOf(code).orElse("desconhecido") + ")";
    }

    private static void addAmount(List<String> differences, long lineCents, long barsCents) {
        if (lineCents != barsCents) {
            differences.add("no número o valor é " + reais(lineCents) + ", nas barras é " + reais(barsCents));
        }
    }

    private static String reais(long cents) {
        return cents == 0
                ? "em branco"
                : NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(BigDecimal.valueOf(cents, 2));
    }
}
