package br.dev.erick.scamradar.analysis.dto;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A page of history; ask for the next one with ?before=nextBefore. */
public record HistoryPage(
        List<AnalysisSummary> items, @Nullable Instant nextBefore) {

    public HistoryPage {
        items = List.copyOf(items);
    }
}
