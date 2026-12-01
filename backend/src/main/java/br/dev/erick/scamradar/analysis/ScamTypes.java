package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import tools.jackson.core.type.TypeReference;

/** The catalog of analysis/scam-types.yml (public API: the scam library reads it too). */
public final class ScamTypes {

    private static final Map<ScamType, ScamTypeInfo> BY_TYPE = load();

    private ScamTypes() {}

    /** Every type has a text (checked by a test); GENERIC is the safety net. */
    public static ScamTypeInfo of(ScamType type) {
        return BY_TYPE.getOrDefault(type, Objects.requireNonNull(BY_TYPE.get(ScamType.GENERIC)));
    }

    public static List<ScamTypeInfo> all() {
        return List.copyOf(BY_TYPE.values());
    }

    private static Map<ScamType, ScamTypeInfo> load() {
        Map<ScamType, Entry> entries =
                YamlCatalog.read("/analysis/scam-types.yml", new TypeReference<Map<ScamType, Entry>>() {});
        Map<ScamType, ScamTypeInfo> byType = new EnumMap<>(ScamType.class);
        entries.forEach((type, entry) -> byType.put(
                type, new ScamTypeInfo(type, entry.title(), entry.howItWorks(), entry.signs(), entry.whatToDo())));
        return byType;
    }

    private record Entry(String title, String howItWorks, List<String> signs, List<String> whatToDo) {}
}
