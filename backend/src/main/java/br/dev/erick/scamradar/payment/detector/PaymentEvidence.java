package br.dev.erick.scamradar.payment.detector;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.TokenKind;
import br.dev.erick.scamradar.payment.model.Barcode;
import br.dev.erick.scamradar.payment.model.BrCode;
import br.dev.erick.scamradar.payment.model.ParsedBoleto;
import br.dev.erick.scamradar.payment.model.PixKey;
import br.dev.erick.scamradar.payment.parser.BoletoParser;
import br.dev.erick.scamradar.payment.parser.BrCodeParser;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Finds boletos, Pix codes, Pix keys and amounts in an evidence, for the payment detectors. */
final class PaymentEvidence {

    private static final Pattern PIX_CODE = Pattern.compile("000201.*?6304[0-9A-Fa-f]{4}");
    private static final Pattern NOT_DIGIT = Pattern.compile("\\D");
    private static final int KEY_CONTEXT = 40;
    private static final int BARCODE_LENGTH = 44;

    private PaymentEvidence() {}

    record FoundBoleto(ParsedBoleto boleto, @Nullable Span span) {}

    record FoundPix(BrCode code, @Nullable Span span) {}

    record FoundKey(PixKey key, Span span) {}

    static List<FoundBoleto> boletos(Evidence evidence) {
        var found = new ArrayList<FoundBoleto>();
        for (Token token : evidence.tokens(TokenKind.DIGITS)) {
            BoletoParser.parse(token.value()).ifPresent(boleto -> found.add(new FoundBoleto(boleto, token.span())));
        }
        for (DecodedCode code : evidence.codes()) {
            if (code.format() == CodeFormat.ITF && code.payload().length() == BARCODE_LENGTH) {
                found.add(new FoundBoleto(BoletoParser.fromBarcode(new Barcode(code.payload())), null));
            }
        }
        return found;
    }

    static List<FoundPix> pixCodes(Evidence evidence) {
        var found = new ArrayList<FoundPix>();
        Matcher matcher = PIX_CODE.matcher(evidence.text());
        while (matcher.find()) {
            Span span = new Span(matcher.start(), matcher.end());
            BrCodeParser.parse(matcher.group()).ifPresent(code -> found.add(new FoundPix(code, span)));
        }
        for (DecodedCode code : evidence.codes()) {
            if (code.format() == CodeFormat.QR_CODE) {
                BrCodeParser.parse(code.payload()).ifPresent(parsed -> found.add(new FoundPix(parsed, null)));
            }
        }
        return found;
    }

    /** Keys written in the text next to "chave" or "pix" (e-mail, phone, CPF, CNPJ, random key). */
    static List<FoundKey> keysInText(Evidence evidence) {
        String lower = evidence.text().toLowerCase(Locale.ROOT);
        var found = new ArrayList<FoundKey>();
        for (Token token : evidence.tokens()) {
            int from = Math.max(0, token.span().start() - KEY_CONTEXT);
            String before = lower.substring(from, token.span().start());
            if (!before.contains("chave") && !before.contains("pix")) {
                continue;
            }
            parseKey(token).ifPresent(key -> found.add(new FoundKey(key, token.span())));
        }
        return found;
    }

    /** Amounts written in the text ("R$ 1.234,56", "300 reais"). */
    static List<BigDecimal> amounts(Evidence evidence) {
        var amounts = new ArrayList<BigDecimal>();
        for (Token token : evidence.tokens(TokenKind.MONEY)) {
            String digits = token.value()
                    .toLowerCase(Locale.ROOT)
                    .replace("r$", "")
                    .replace("reais", "")
                    .replace(".", "")
                    .replace(",", ".")
                    .strip();
            try {
                amounts.add(new BigDecimal(digits));
            } catch (NumberFormatException e) {
                // not an amount after all ("R$ ,"): ignore
            }
        }
        return amounts;
    }

    static boolean anyEquals(List<BigDecimal> amounts, BigDecimal amount) {
        return amounts.stream().anyMatch(candidate -> candidate.compareTo(amount) == 0);
    }

    private static Optional<PixKey> parseKey(Token token) {
        Optional<PixKey> key = PixKey.parse(token.value());
        if (key.isPresent()) {
            return key;
        }
        String digits = NOT_DIGIT.matcher(token.value()).replaceAll("");
        boolean phoneLike = digits.length() == 10 || digits.length() == 11;
        return phoneLike ? PixKey.parse("+55" + digits) : Optional.empty();
    }
}
