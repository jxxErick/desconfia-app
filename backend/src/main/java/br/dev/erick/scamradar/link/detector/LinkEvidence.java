package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.TokenKind;
import br.dev.erick.scamradar.analysis.spi.Tokenizer;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The links of an evidence with their offline facts: written in the text or read from a QR code (RF03). */
final class LinkEvidence {

    // a Pix QR code (BR Code) carries an address for the bank, not for people: the payment checks read it
    private static final String BR_CODE_START = "000201";

    private LinkEvidence() {}

    /** @param span where it is in the text; none when it came from a QR code */
    record FoundLink(LinkFacts facts, @Nullable Span span) {

        boolean fromQrCode() {
            return span == null;
        }

        /** The reason of a signal, telling where the link was when nobody could see it. */
        String why(String why) {
            return fromQrCode() ? why + " Esse link estava no QR code." : why;
        }
    }

    static List<FoundLink> links(Evidence evidence, LinkInspector inspector) {
        var links = new ArrayList<FoundLink>();
        for (Token token : evidence.tokens(TokenKind.URL)) {
            String written =
                    evidence.text().substring(token.span().start(), token.span().end());
            boolean readByOcr = evidence.readByOcr(token.span());
            inspector
                    .inspect(written)
                    // from a print, "ltau.com.br" is more likely a misread "itau.com.br" than a copy: say nothing
                    .filter(facts -> !readByOcr
                            || facts.officialBrand() != null
                            || !inspector.couldBeMisreadOfficial(facts.url()))
                    .ifPresent(facts -> links.add(new FoundLink(facts, token.span())));
        }
        Set<String> seen = new HashSet<>();
        links.forEach(found -> seen.add(found.facts().url().text()));
        for (String read : qrLinks(evidence)) {
            inspector
                    .inspect(read)
                    .filter(facts -> seen.add(facts.url().text()))
                    .ifPresent(facts -> links.add(new FoundLink(facts, null)));
        }
        return links;
    }

    static boolean hasLinks(Evidence evidence) {
        return !evidence.tokens(TokenKind.URL).isEmpty() || !qrLinks(evidence).isEmpty();
    }

    private static List<String> qrLinks(Evidence evidence) {
        var links = new ArrayList<String>();
        for (DecodedCode code : evidence.codes()) {
            String payload = code.payload();
            if (code.format() != CodeFormat.QR_CODE || payload.strip().startsWith(BR_CODE_START)) {
                continue;
            }
            for (Token token : Tokenizer.tokenize(payload)) {
                if (token.kind() == TokenKind.URL) {
                    links.add(
                            payload.substring(token.span().start(), token.span().end()));
                }
            }
        }
        return links;
    }
}
