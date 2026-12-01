package br.dev.erick.scamradar.message.detector;

import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.TokenKind;
import org.springframework.stereotype.Component;

/** A phone number from outside Brazil (+1, +44...) in a message about Brazilian matters. */
@Component
public class ForeignPhoneDetector implements SignalDetector {

    static final String CODE = "PHONE_FOREIGN";
    private static final String BRAZIL = "+55";

    @Override
    public String id() {
        return CODE;
    }

    @Override
    public boolean supports(Evidence evidence) {
        return !evidence.tokens(TokenKind.PHONE).isEmpty();
    }

    @Override
    public Detection detect(Evidence evidence) {
        return evidence.tokens(TokenKind.PHONE).stream()
                .filter(ForeignPhoneDetector::isForeign)
                .findFirst()
                .map(ForeignPhoneDetector::signal)
                .map(Detection::of)
                .orElseGet(Detection::nothing);
    }

    private static boolean isForeign(Token phone) {
        return phone.value().startsWith("+") && !phone.value().startsWith(BRAZIL);
    }

    private static Signal signal(Token phone) {
        return new Signal(
                CODE,
                Severity.MEDIUM,
                0.7,
                "Número de fora do Brasil",
                "O número começa com um código de outro país. Bancos, lojas e órgãos brasileiros não falam com você"
                        + " por números estrangeiros.",
                phone.span(),
                ScamType.GENERIC,
                phone.value());
    }
}
