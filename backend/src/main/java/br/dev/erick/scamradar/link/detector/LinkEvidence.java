package br.dev.erick.scamradar.link.detector;

import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.TokenKind;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.service.LinkInspector;
import java.util.ArrayList;
import java.util.List;

/** The links of an evidence with their offline facts and where they are in the text. */
final class LinkEvidence {

    private LinkEvidence() {}

    record FoundLink(LinkFacts facts, Span span) {}

    static List<FoundLink> links(Evidence evidence, LinkInspector inspector) {
        var links = new ArrayList<FoundLink>();
        for (Token token : evidence.tokens(TokenKind.URL)) {
            String written =
                    evidence.text().substring(token.span().start(), token.span().end());
            inspector.inspect(written).ifPresent(facts -> links.add(new FoundLink(facts, token.span())));
        }
        return links;
    }

    static boolean hasLinks(Evidence evidence) {
        return !evidence.tokens(TokenKind.URL).isEmpty();
    }
}
