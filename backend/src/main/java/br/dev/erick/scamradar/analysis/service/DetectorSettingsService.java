package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.dto.DetectorSettingRequest;
import br.dev.erick.scamradar.analysis.dto.DetectorSettingResponse;
import br.dev.erick.scamradar.analysis.model.DetectorGroup;
import br.dev.erick.scamradar.analysis.model.DetectorSetting;
import br.dev.erick.scamradar.analysis.model.DetectorSettings;
import br.dev.erick.scamradar.analysis.repository.AnalysisRepository;
import br.dev.erick.scamradar.analysis.repository.DetectorSettingRepository;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

/**
 * The guardian's switch and weight for each detector (RF43), with the names they have on the settings page
 * (analysis/detectors.yml). The AI detector is not here: the AI switch rules it.
 */
@Service
public class DetectorSettingsService {

    static final Duration FIRED_WINDOW = Duration.ofDays(90);

    private static final Logger log = LoggerFactory.getLogger(DetectorSettingsService.class);
    private static final Map<String, CatalogEntry> CATALOG =
            YamlCatalog.read("/analysis/detectors.yml", new TypeReference<Map<String, CatalogEntry>>() {});

    private final DetectorSettingRepository repository;
    private final AnalysisRepository analyses;
    private final DetectorRunner runner;
    private final Clock clock;

    public DetectorSettingsService(
            DetectorSettingRepository repository, AnalysisRepository analyses, DetectorRunner runner, Clock clock) {
        this.repository = repository;
        this.analyses = analyses;
        this.runner = runner;
        this.clock = clock;
    }

    /** What the analysis starting now uses. */
    @Transactional(readOnly = true)
    public DetectorSettings current() {
        return DetectorSettings.of(repository.findAll());
    }

    /** In the order of the catalog; one the catalog forgot (a test forbids it) goes last, by its id. */
    @Transactional(readOnly = true)
    public List<DetectorSettingResponse> list() {
        Set<String> configurable = Set.copyOf(runner.configurableIds());
        Map<String, DetectorSetting> settings = repository.findAll().stream()
                .collect(Collectors.toMap(DetectorSetting::detectorId, Function.identity()));
        Map<String, Long> fired = fired();
        return Stream.concat(
                        CATALOG.keySet().stream().filter(configurable::contains),
                        configurable.stream()
                                .filter(id -> !CATALOG.containsKey(id))
                                .sorted())
                .map(id -> response(id, settings.get(id), fired.getOrDefault(id, 0L)))
                .toList();
    }

    @Transactional
    public DetectorSettingResponse update(String id, DetectorSettingRequest request) {
        if (!runner.configurableIds().contains(id)) {
            throw NotFoundException.of("o detector");
        }
        boolean enabled = request.enabled();
        double weight = request.weight();
        Instant now = clock.instant();
        DetectorSetting setting = repository
                .findById(id)
                .map(existing -> {
                    existing.change(enabled, weight, now);
                    return existing;
                })
                .orElseGet(() -> new DetectorSetting(id, enabled, weight, now));
        repository.save(setting);
        log.info("Detector {} set {} with weight {} by a guardian", id, enabled ? "on" : "off", weight);
        return response(id, setting, fired().getOrDefault(id, 0L));
    }

    /** The detector ids in the catalog, to check it against the detectors there are. */
    static Set<String> catalogIds() {
        return CATALOG.keySet();
    }

    private Map<String, Long> fired() {
        return analyses.firedSince(clock.instant().minus(FIRED_WINDOW)).stream()
                .collect(Collectors.toMap(
                        AnalysisRepository.FiredRow::getDetector, AnalysisRepository.FiredRow::getTotal));
    }

    private static DetectorSettingResponse response(String id, @Nullable DetectorSetting setting, long fired) {
        CatalogEntry entry = CATALOG.get(id);
        return new DetectorSettingResponse(
                id,
                entry == null ? id : entry.title(),
                entry == null ? "OTHER" : entry.group().name(),
                setting == null || setting.enabled(),
                setting == null ? 1.0 : setting.weight(),
                fired);
    }

    private record CatalogEntry(DetectorGroup group, String title) {}
}
