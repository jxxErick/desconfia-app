package br.dev.erick.scamradar.message.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The versioned catalog of text patterns (message/message-patterns.yml), compiled once. */
public final class MessagePatterns {

    private static final String CATALOG = "/message/message-patterns.yml";

    private final Map<String, MessagePattern> byCode;

    private MessagePatterns(Map<String, MessagePattern> byCode) {
        this.byCode = Map.copyOf(byCode);
    }

    public static MessagePatterns load() {
        try (InputStream yaml = MessagePatterns.class.getResourceAsStream(CATALOG)) {
            if (yaml == null) {
                throw new IllegalStateException("missing " + CATALOG);
            }
            Map<String, Entry> entries =
                    YAMLMapper.builder().build().readValue(yaml, new TypeReference<Map<String, Entry>>() {});
            return new MessagePatterns(entries.entrySet().stream()
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, entry -> entry.getValue().compile(entry.getKey()))));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public MessagePattern get(String code) {
        MessagePattern pattern = byCode.get(code);
        if (pattern == null) {
            throw new IllegalArgumentException("no message pattern " + code);
        }
        return pattern;
    }

    public int size() {
        return byCode.size();
    }

    record Entry(
            Severity severity,
            double confidence,
            ScamType scamType,
            String title,
            String why,
            List<String> patterns,
            @Nullable List<String> unless) {

        MessagePattern compile(String code) {
            return new MessagePattern(
                    code,
                    severity,
                    confidence,
                    scamType,
                    title,
                    why,
                    patterns.stream().map(Pattern::compile).toList(),
                    (unless == null ? List.<String>of() : unless)
                            .stream().map(Pattern::compile).toList());
        }
    }
}
