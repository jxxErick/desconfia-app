package br.dev.erick.scamradar.payment.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param sourceUrl the Central Bank's ParticipantesSTR.csv
 * @param minimumBanks a download with fewer banks than this is treated as broken
 */
@Validated
@ConfigurationProperties("scamradar.banks")
public record BankProperties(@NotNull URI sourceUrl, @Min(1) int minimumBanks) {}
