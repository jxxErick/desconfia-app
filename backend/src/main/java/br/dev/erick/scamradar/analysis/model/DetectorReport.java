package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.Signal;
import java.util.List;

/** All detector results of one analysis. */
public record DetectorReport(List<DetectorResult> results) {

    public DetectorReport {
        results = List.copyOf(results);
    }

    public List<Signal> signals() {
        return results.stream()
                .flatMap(result -> result.detection().signals().stream())
                .toList();
    }

    public List<Finding> findings() {
        return results.stream()
                .flatMap(result -> result.detection().findings().stream())
                .toList();
    }

    public int applicable() {
        return results.size();
    }

    public int failed() {
        return (int) results.stream().filter(DetectorResult::notChecked).count();
    }
}
