package br.dev.erick.scamradar.analysis.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The guardian's choices as one analysis starts (RF43): the detectors switched off and the weights that are not 1.
 * Read once per analysis, so a change in the middle of one waits for the next.
 */
public record DetectorSettings(Set<String> disabled, Map<String, Double> weights) {

    public static final DetectorSettings DEFAULTS = new DetectorSettings(Set.of(), Map.of());

    public DetectorSettings {
        disabled = Set.copyOf(disabled);
        weights = Map.copyOf(weights);
    }

    public static DetectorSettings of(List<DetectorSetting> settings) {
        return new DetectorSettings(
                settings.stream()
                        .filter(setting -> !setting.enabled())
                        .map(DetectorSetting::detectorId)
                        .collect(Collectors.toSet()),
                settings.stream()
                        .filter(setting -> setting.weight() != 1.0)
                        .collect(Collectors.toMap(DetectorSetting::detectorId, DetectorSetting::weight)));
    }

    public boolean enabled(String detectorId) {
        return !disabled.contains(detectorId);
    }

    public double weight(String detectorId) {
        return weights.getOrDefault(detectorId, 1.0);
    }

    /**
     * The weight of each signal code, for the scoring: a signal weighs what the detector that found it weighs. The
     * signals of the combination rules and of the AI keep 1.
     */
    public Map<String, Double> signalWeights(DetectorReport report) {
        Map<String, Double> byCode = new HashMap<>();
        for (DetectorResult result : report.results()) {
            double weight = weight(result.detectorId());
            if (weight != 1.0) {
                result.detection().signals().forEach(signal -> byCode.merge(signal.code(), weight, Math::max));
            }
        }
        return byCode;
    }
}
