package br.dev.erick.scamradar.intake.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param enabled read the text of prints and photos (RF05); turns itself off when the program is missing
 * @param command the Tesseract program
 * @param languages Tesseract language models joined by "+", e.g. "por"
 * @param timeout per picture
 */
@Validated
@ConfigurationProperties("scamradar.ocr")
public record OcrProperties(
        boolean enabled,
        @NotBlank String command,
        @NotBlank String languages,
        @NotNull Duration timeout) {}
