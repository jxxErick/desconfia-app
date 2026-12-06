package br.dev.erick.scamradar.analysis.dto;

import java.util.List;

/**
 * How long the family's messages keep their raw content (RF44).
 *
 * @param days the period in force
 * @param options the periods the guardian can choose, shortest first
 */
public record RetentionResponse(int days, List<Option> options) {

    /**
     * @param erasesNow how many analyses older than this still keep their content: choosing it erases them at the
     *     next run, which the screen says before saving
     */
    public record Option(int days, long erasesNow) {}
}
