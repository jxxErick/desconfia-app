package br.dev.erick.scamradar.brand.service;

import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.model.BrandDefinition;
import br.dev.erick.scamradar.shared.text.NormalizedText;
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds brand names in a text: whole-word aliases plus the extra patterns, over the folded text. */
final class BrandMatcher {

    private static final String NOT_A_WORD_CHAR = "[^\\p{L}\\p{N}]";
    private static final int ALIAS_GROUP = 1;
    private static final int WHOLE_MATCH = 0;

    private final List<BrandInfo> brands;
    private final List<Probe> probes;

    private BrandMatcher(List<BrandInfo> brands, List<Probe> probes) {
        this.brands = List.copyOf(brands);
        this.probes = List.copyOf(probes);
    }

    static BrandMatcher of(List<BrandDefinition> definitions) {
        var brands = new ArrayList<BrandInfo>();
        var probes = new ArrayList<Probe>();
        for (BrandDefinition definition : definitions) {
            BrandInfo brand = definition.info();
            brands.add(brand);
            for (String alias : brand.aliases()) {
                probes.add(new Probe(brand, alias, wholeWord(alias), ALIAS_GROUP));
            }
            for (String pattern : definition.patterns()) {
                probes.add(new Probe(brand, brand.name(), Pattern.compile(pattern), WHOLE_MATCH));
            }
        }
        return new BrandMatcher(brands, probes);
    }

    List<BrandInfo> brands() {
        return brands;
    }

    List<BrandMention> mentionsIn(String text) {
        NormalizedText folded = TextNormalizer.normalizeWithOffsets(text);
        Map<String, BrandMention> firstByBrand = new LinkedHashMap<>();
        for (Probe probe : probes) {
            Matcher matcher = probe.pattern().matcher(folded.value());
            if (!matcher.find() || matcher.end(probe.group()) <= matcher.start(probe.group())) {
                continue;
            }
            int start = folded.originalStart(matcher.start(probe.group()));
            int end = folded.originalEnd(matcher.end(probe.group()));
            var mention = new BrandMention(probe.brand(), probe.alias(), start, end);
            firstByBrand.merge(probe.brand().name(), mention, (a, b) -> a.start() <= b.start() ? a : b);
        }
        return firstByBrand.values().stream()
                .sorted(Comparator.comparingInt(BrandMention::start))
                .toList();
    }

    Optional<BrandInfo> byBankCode(String code) {
        return brands.stream().filter(brand -> brand.usesBankCode(code)).findFirst();
    }

    private static Pattern wholeWord(String alias) {
        return Pattern.compile(
                "(?:^|" + NOT_A_WORD_CHAR + ")(" + Pattern.quote(alias) + ")(?=$|" + NOT_A_WORD_CHAR + ")");
    }

    private record Probe(BrandInfo brand, String alias, Pattern pattern, int group) {}
}
