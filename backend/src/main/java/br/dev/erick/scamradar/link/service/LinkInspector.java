package br.dev.erick.scamradar.link.service;

import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.link.model.EditDistance;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.model.LinkLists;
import br.dev.erick.scamradar.link.model.OcrMisreads;
import br.dev.erick.scamradar.link.model.ParsedUrl;
import br.dev.erick.scamradar.link.parser.UrlParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The offline facts of a link: official or imitation, and the cheap warning signs (RF21, RF23, RF24). */
@Component
public class LinkInspector {

    private static final int MIN_NAME_INSIDE_LABEL = 4;
    private static final int MIN_NAME_FOR_TYPO = 4;
    private static final int SHORT_NAME = 5;
    private static final Set<String> PHISHY_WORDS = Set.of(
            "seguranca",
            "seguro",
            "app",
            "login",
            "conta",
            "contas",
            "online",
            "acesso",
            "atualiza",
            "atualizacao",
            "cliente",
            "clientes",
            "pix",
            "bank",
            "web",
            "br",
            "digital",
            "cadastro",
            "suporte",
            "oficial",
            "24h",
            "net",
            "mobile",
            "token",
            "desbloqueio",
            "regulariza",
            "premio",
            "valores");
    private static final Set<String> GOV_LABELS = Set.of("gov", "govbr", "governo");

    private final Brands brands;
    private final LinkLists lists;

    public LinkInspector(Brands brands) {
        this.brands = brands;
        this.lists = LinkLists.load();
    }

    public Optional<LinkFacts> inspect(String written) {
        return UrlParser.parse(written).map(this::facts);
    }

    public LinkFacts facts(ParsedUrl url) {
        BrandInfo official = brands.all().stream()
                .filter(brand -> !url.ipAddress() && brand.ownsHost(url.host()))
                .findFirst()
                .orElse(null);
        BrandInfo imitated = official == null ? imitatedBrand(url) : null;
        boolean shortener = lists.isShortener(url);
        boolean riskyTld = !url.ipAddress() && lists.isRiskyTld(url);
        boolean freeHosting = lists.isFreeHosting(url);
        boolean fakeGov = official == null && pretendsToBeGov(url);
        return new LinkFacts(
                url,
                official == null ? null : official.name(),
                imitated == null ? null : imitated.name(),
                imitated == null || imitated.officialDomains().isEmpty()
                        ? null
                        : imitated.officialDomains().getFirst(),
                shortener,
                riskyTld,
                freeHosting,
                fakeGov,
                flags(url, shortener, riskyTld, freeHosting, fakeGov));
    }

    /** Whether OCR could have turned an official address into this one ("ltau.com.br", "nubank.corn.br"). */
    public boolean couldBeMisreadOfficial(ParsedUrl url) {
        if (url.ipAddress()) {
            return false;
        }
        String read = OcrMisreads.canonical(url.host());
        return brands.all().stream()
                .flatMap(brand -> brand.officialDomains().stream())
                .map(OcrMisreads::canonical)
                .anyMatch(official -> read.equals(official) || read.endsWith("." + official));
    }

    private @Nullable BrandInfo imitatedBrand(ParsedUrl url) {
        if (url.ipAddress()) {
            return null;
        }
        for (BrandInfo brand : brands.all()) {
            if (namesBrand(url, brand) || typoOf(url, brand)) {
                return brand;
            }
        }
        return null;
    }

    // "itau-seguranca.com", "nubank.conta-segura.app", "caixatem-app.com": the brand is a label, or a label made of
    // the brand plus a typical phishing word; "amazonia.org" is not Amazon
    private static boolean namesBrand(ParsedUrl url, BrandInfo brand) {
        for (String name : names(brand)) {
            for (String label : url.labels()) {
                if (label.equals(name)) {
                    return true;
                }
                if (name.length() >= MIN_NAME_INSIDE_LABEL && label.length() > name.length()) {
                    String rest = label.startsWith(name)
                            ? label.substring(name.length())
                            : label.endsWith(name) ? label.substring(0, label.length() - name.length()) : null;
                    if (rest != null && PHISHY_WORDS.contains(rest)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // "ltau.com" vs "itau.com.br": one letter away from an official name
    private static boolean typoOf(ParsedUrl url, BrandInfo brand) {
        String site = url.site();
        int dot = site.indexOf('.');
        String siteName = dot < 0 ? site : site.substring(0, dot);
        for (String domain : brand.officialDomains()) {
            int officialDot = domain.indexOf('.');
            String official = officialDot < 0 ? domain : domain.substring(0, officialDot);
            if (official.length() < MIN_NAME_FOR_TYPO || official.equals(siteName)) {
                continue;
            }
            // a second edit only counts between names of the same length (swapped letters, digit for letter)
            int allowed = official.length() > SHORT_NAME && official.length() == siteName.length() ? 2 : 1;
            if (EditDistance.between(siteName, official) <= allowed) {
                return true;
            }
        }
        return false;
    }

    private static List<String> names(BrandInfo brand) {
        var names = new ArrayList<String>();
        brand.aliases().forEach(alias -> names.add(alias.replaceAll("[^a-z0-9]", "")));
        brand.officialDomains().forEach(domain -> {
            int dot = domain.indexOf('.');
            names.add(dot < 0 ? domain : domain.substring(0, dot));
        });
        return names.stream()
                .filter(name -> name.length() >= 2)
                .map(name -> name.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }

    private static boolean pretendsToBeGov(ParsedUrl url) {
        if (url.ipAddress() || url.hostIsUnder("gov.br")) {
            return false;
        }
        return url.labels().stream().anyMatch(label -> GOV_LABELS.contains(label) || label.startsWith("govbr"));
    }

    private static List<String> flags(
            ParsedUrl url, boolean shortener, boolean riskyTld, boolean freeHosting, boolean fakeGov) {
        var flags = new ArrayList<String>();
        if (url.ipAddress()) {
            flags.add("Endereço com números (IP) no lugar do nome");
        }
        if (url.isPunycode()) {
            flags.add("Letras de outro alfabeto disfarçadas (punycode)");
        }
        if (shortener) {
            flags.add("Link encurtado: esconde o endereço de verdade");
        }
        if (riskyTld) {
            flags.add("Terminação ." + url.topLevelDomain() + ", muito usada em golpes");
        }
        if (freeHosting) {
            flags.add("Site em hospedagem gratuita");
        }
        if (fakeGov) {
            flags.add("Usa \"gov\" no nome, mas não termina em .gov.br");
        }
        if (url.isPlainHttp()) {
            flags.add("Sem cadeado (http)");
        }
        return flags;
    }
}
