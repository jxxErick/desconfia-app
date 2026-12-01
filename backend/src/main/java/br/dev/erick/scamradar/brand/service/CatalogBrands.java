package br.dev.erick.scamradar.brand.service;

import br.dev.erick.scamradar.brand.BrandCategory;
import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.brand.model.BrandDefinition;
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The versioned catalog (brand/brands.yml) in memory: the seed of the table and the brands of unit tests. */
public final class CatalogBrands implements Brands {

    private static final String CATALOG = "/brand/brands.yml";

    private final List<BrandDefinition> definitions;
    private final BrandMatcher matcher;

    private CatalogBrands(List<BrandDefinition> definitions) {
        this.definitions = List.copyOf(definitions);
        this.matcher = BrandMatcher.of(definitions);
    }

    public static CatalogBrands load() {
        return new CatalogBrands(definitions());
    }

    /** The catalog entries, aliases already folded. */
    public static List<BrandDefinition> definitions() {
        try (InputStream yaml = CatalogBrands.class.getResourceAsStream(CATALOG)) {
            if (yaml == null) {
                throw new IllegalStateException("missing " + CATALOG);
            }
            List<Entry> entries = YAMLMapper.builder().build().readValue(yaml, new TypeReference<List<Entry>>() {});
            return entries.stream().map(Entry::toDefinition).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<BrandDefinition> entries() {
        return definitions;
    }

    @Override
    public List<BrandInfo> all() {
        return matcher.brands();
    }

    @Override
    public List<BrandMention> mentionsIn(String text) {
        return matcher.mentionsIn(text);
    }

    @Override
    public Optional<BrandInfo> byBankCode(String code) {
        return matcher.byBankCode(code);
    }

    /** One brand as written in the YAML file. */
    record Entry(
            String name,
            BrandCategory category,
            @Nullable List<String> aliases,
            @Nullable List<String> patterns,
            @Nullable List<String> domains,
            @Nullable List<String> phones,
            @Nullable List<String> bankCodes) {

        BrandDefinition toDefinition() {
            var info = new BrandInfo(
                    name,
                    category,
                    orEmpty(aliases).stream().map(TextNormalizer::normalize).toList(),
                    orEmpty(domains),
                    orEmpty(phones),
                    orEmpty(bankCodes));
            return new BrandDefinition(info, orEmpty(patterns));
        }

        private static List<String> orEmpty(@Nullable List<String> values) {
            return values == null ? List.of() : values;
        }
    }
}
