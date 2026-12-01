package br.dev.erick.scamradar.link.model;

import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.List;
import tools.jackson.core.type.TypeReference;

/** link/link-lists.yml: shorteners, risky top-level domains and free hosting. */
public record LinkLists(List<String> shorteners, List<String> riskyTlds, List<String> freeHosting) {

    public LinkLists {
        shorteners = List.copyOf(shorteners);
        riskyTlds = List.copyOf(riskyTlds);
        freeHosting = List.copyOf(freeHosting);
    }

    public static LinkLists load() {
        return YamlCatalog.read("/link/link-lists.yml", new TypeReference<LinkLists>() {});
    }

    public boolean isShortener(ParsedUrl url) {
        return shorteners.stream().anyMatch(url::hostIsUnder);
    }

    public boolean isRiskyTld(ParsedUrl url) {
        return riskyTlds.contains(url.topLevelDomain());
    }

    public boolean isFreeHosting(ParsedUrl url) {
        return freeHosting.stream().anyMatch(url::hostIsUnder);
    }
}
