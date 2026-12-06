package br.dev.erick.scamradar.family.dto;

import java.util.List;

/**
 * The guardian's dashboard (RF41). Months come oldest first, the current one last, with zeros where nothing happened;
 * the scam types and brands are those of what was flagged in the whole period, most first.
 */
public record DashboardResponse(List<Month> months, List<ScamTypeFigure> scamTypes, List<BrandFigure> brands) {

    /**
     * @param month "2026-12"
     * @param avoided help requests the guardian answered "É golpe" that month
     */
    public record Month(
            String month, long noSigns, long suspicious, long likelyScam, long inconclusive, long avoided) {}

    public record ScamTypeFigure(String code, String title, long count) {}

    public record BrandFigure(String name, long count) {}
}
