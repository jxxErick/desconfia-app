package br.dev.erick.scamradar.analysis.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** The guardian's switch and weight for one detector (RF43). Without a row, the detector is on, with weight 1. */
@Entity
@Table(name = "detector_setting")
public class DetectorSetting {

    public static final double MIN_WEIGHT = 0.25;
    public static final double MAX_WEIGHT = 2.0;

    @Id
    @Column(name = "detector_id")
    private String detectorId;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private double weight;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DetectorSetting() {}

    public DetectorSetting(String detectorId, boolean enabled, double weight, Instant now) {
        checkWeight(weight);
        this.detectorId = detectorId;
        this.enabled = enabled;
        this.weight = weight;
        this.updatedAt = now;
    }

    public void change(boolean enabled, double weight, Instant now) {
        checkWeight(weight);
        this.enabled = enabled;
        this.weight = weight;
        this.updatedAt = now;
    }

    private static void checkWeight(double weight) {
        if (weight < MIN_WEIGHT || weight > MAX_WEIGHT) {
            throw new IllegalArgumentException("weight out of range: " + weight);
        }
    }

    public String detectorId() {
        return detectorId;
    }

    public boolean enabled() {
        return enabled;
    }

    public double weight() {
        return weight;
    }
}
