package br.dev.erick.scamradar.analysis.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One line of the history (RF14). */
public record AnalysisSummary(
        UUID id,
        String ownerName,
        String status,
        @Nullable Integer score,
        @Nullable String verdict,
        @Nullable String verdictLabel,
        @Nullable String scamTitle,
        String preview,
        Instant createdAt) {}
