package br.dev.erick.scamradar.analysis.dto;

/**
 * One detector on the settings page (RF43).
 *
 * @param fired analyses of the last 90 days where it found something
 */
public record DetectorSettingResponse(
        String id, String title, String group, boolean enabled, double weight, long fired) {}
