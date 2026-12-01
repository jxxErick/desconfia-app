package br.dev.erick.scamradar.payment.parser;

import br.dev.erick.scamradar.payment.model.BankSlipLine;
import br.dev.erick.scamradar.payment.model.Barcode;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.model.Source;
import br.dev.erick.scamradar.payment.model.UtilityLine;
import java.util.Optional;
import java.util.regex.Pattern;

/** Recognizes a pasted boleto: the 47-digit line, the 48-digit utility line or the 44 digits of the bars. */
public final class BoletoParser {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-]");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    private BoletoParser() {}

    public static Optional<ParsedBoleto> parse(String pasted) {
        String digits = SEPARATORS.matcher(pasted).replaceAll("");
        if (!DIGITS.matcher(digits).matches()) {
            return Optional.empty();
        }
        return switch (digits.length()) {
            case BankSlipLine.LENGTH -> Optional.of(new ParsedBoleto.BankSlip(new BankSlipLine(digits), Source.LINE));
            case UtilityLine.LENGTH ->
                digits.charAt(0) == '8'
                        ? Optional.of(new ParsedBoleto.Utility(new UtilityLine(digits), Source.LINE))
                        : Optional.empty();
            case Barcode.LENGTH -> Optional.of(fromBarcode(new Barcode(digits)));
            default -> Optional.empty();
        };
    }

    public static ParsedBoleto fromBarcode(Barcode barcode) {
        return barcode.isUtility()
                ? new ParsedBoleto.Utility(UtilityLine.fromBarcode(barcode), Source.BARCODE)
                : new ParsedBoleto.BankSlip(BankSlipLine.fromBarcode(barcode), Source.BARCODE);
    }
}
