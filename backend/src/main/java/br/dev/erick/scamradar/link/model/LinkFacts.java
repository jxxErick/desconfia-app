package br.dev.erick.scamradar.link.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What can be told about a link without touching the network.
 *
 * @param officialBrand the brand that owns the host, when it is an official site
 * @param imitatedBrand the brand the link pretends to be, when it is not official
 * @param imitatedDomain an official domain of that brand, for "it looks like itau.com.br"
 * @param flags plain-language notes (pt-BR): shortener, risky ending, free hosting...
 */
public record LinkFacts(
        ParsedUrl url,
        @Nullable String officialBrand,
        @Nullable String imitatedBrand,
        @Nullable String imitatedDomain,
        boolean shortener,
        boolean riskyTld,
        boolean freeHosting,
        boolean fakeGov,
        List<String> flags) {

    public LinkFacts {
        flags = List.copyOf(flags);
    }

    public boolean isOfficial() {
        return officialBrand != null;
    }
}
