package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.Detection;

/** What one detector returned on one evidence, and how it went. */
public record DetectorResult(String detectorId, DetectorRunStatus status, long millis, Detection detection) {

    public boolean notChecked() {
        return status != DetectorRunStatus.OK;
    }
}
