package br.dev.erick.scamradar.analysis.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.jspecify.annotations.Nullable;

/** How one detector did on one analysis: ok, timeout or error, and how long it took. */
@Entity
@Table(name = "detector_run")
public class DetectorRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    @Column(name = "detector_id", nullable = false)
    private String detectorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DetectorRunStatus status;

    @Column(nullable = false)
    private long millis;

    protected DetectorRun() {}

    DetectorRun(Analysis analysis, String detectorId, DetectorRunStatus status, long millis) {
        this.analysis = analysis;
        this.detectorId = detectorId;
        this.status = status;
        this.millis = millis;
    }

    public String detectorId() {
        return detectorId;
    }

    public DetectorRunStatus status() {
        return status;
    }

    public long millis() {
        return millis;
    }

    public boolean notChecked() {
        return status != DetectorRunStatus.OK;
    }
}
