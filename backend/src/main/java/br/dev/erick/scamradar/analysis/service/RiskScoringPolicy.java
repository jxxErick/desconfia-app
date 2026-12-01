package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.model.RiskAssessment;
import br.dev.erick.scamradar.analysis.spi.Signal;
import java.util.List;
import java.util.Map;

/** Turns signals into the Golpômetro and the verdict. One implementation today (noisy-OR); swappable by design. */
public interface RiskScoringPolicy {

    /**
     * @param weights per detector id, 1.0 when absent (RF43)
     * @param applicable detectors that ran on this evidence
     * @param failed of those, how many errored or timed out ("not checked")
     */
    RiskAssessment assess(
            List<Signal> signals, Map<String, Double> weights, boolean hasContent, int applicable, int failed);
}
