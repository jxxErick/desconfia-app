package br.dev.erick.scamradar.analysis.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Everything the result screen shows (RF10-RF13).
 *
 * @param text the analyzed text (highlights point into it); null after the retention period
 * @param files the prints, photos and PDFs sent with it (none after the retention period, nor x-rays)
 * @param notChecked how many checks did not answer this time
 * @param purgedAt when retention erased the text, the files and the x-rays (RF44)
 */
public record AnalysisResponse(
        UUID id,
        String status,
        String source,
        String ownerName,
        @Nullable String text,
        List<FileResponse> files,
        @Nullable Integer score,
        @Nullable String verdict,
        @Nullable String verdictLabel,
        @Nullable String scamType,
        @Nullable String scamTitle,
        @Nullable String summary,
        List<String> whatToDo,
        boolean aiUsed,
        List<SignalResponse> signals,
        List<FindingResponse> findings,
        int notChecked,
        Instant createdAt,
        @Nullable Instant completedAt,
        @Nullable Instant purgedAt) {}
