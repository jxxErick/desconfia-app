package br.dev.erick.scamradar.shared.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Reads the YAML catalogs versioned with the code (patterns, rules, brands, scam types). */
public final class YamlCatalog {

    private static final YAMLMapper YAML = YAMLMapper.builder().build();

    private YamlCatalog() {}

    /** A missing or broken catalog is a packaging bug: fail on startup, loudly. */
    public static <T> T read(String classpathResource, TypeReference<T> type) {
        try (InputStream yaml = YamlCatalog.class.getResourceAsStream(classpathResource)) {
            if (yaml == null) {
                throw new IllegalStateException("missing catalog " + classpathResource);
            }
            return YAML.readValue(yaml, type);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read catalog " + classpathResource, e);
        }
    }
}
