package br.dev.erick.scamradar.family.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A help request as the inbox and the "my answers" page show it.
 *
 * @param excerpt the start of the message, null once retention purged the content
 */
public record HelpRequestResponse(
        long id,
        UUID analysisId,
        String requesterName,
        boolean automatic,
        @Nullable String note,
        String status,
        @Nullable String answer,
        @Nullable String answerLabel,
        @Nullable String answerNote,
        @Nullable String answeredByName,
        Instant createdAt,
        @Nullable Instant answeredAt,
        @Nullable String verdict,
        @Nullable Integer score,
        @Nullable String scamTitle,
        @Nullable String excerpt) {}
