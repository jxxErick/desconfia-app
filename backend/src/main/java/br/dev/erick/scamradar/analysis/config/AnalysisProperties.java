package br.dev.erick.scamradar.analysis.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param detectorTimeout per detector (RNF02: 2 s)
 * @param networkDetectorTimeout for detectors that call the network (4 s)
 * @param retentionDays the raw text is erased after this many days (RF44)
 * @param liveUpdatesTimeout how long the live results stream stays open
 * @param maxFiles prints, photos or PDFs per analysis (each up to the multipart limit, RF02)
 * @param extractionTimeout per extractor: reading a PDF or the text of a print
 * @param aiDetectorTimeout for detectors that ask the AI, after the first verdict: waiting for its turn (one AI call
 *     at a time) plus the call itself
 */
@Validated
@ConfigurationProperties("scamradar.analysis")
public record AnalysisProperties(
        @NotNull Duration detectorTimeout,
        @NotNull Duration networkDetectorTimeout,
        @Min(1) int retentionDays,
        @NotNull Duration liveUpdatesTimeout,
        @Min(1) int maxFiles,
        @NotNull Duration extractionTimeout,
        @NotNull Duration aiDetectorTimeout) {}
