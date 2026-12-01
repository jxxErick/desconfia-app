package br.dev.erick.scamradar.shared.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Where uploads live (the /data volume in Docker). */
@Validated
@ConfigurationProperties("scamradar.files")
public record FileProperties(@NotBlank String dir) {}
