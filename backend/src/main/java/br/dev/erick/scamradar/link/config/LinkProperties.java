package br.dev.erick.scamradar.link.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param rdapEnabled off in tests, so nothing leaves the machine
 * @param registroBr RDAP server of the .br registry
 * @param ianaBootstrap the IANA list of RDAP servers by top-level domain
 * @param rdapTimeout per call (the detector itself has 4 s)
 * @param cacheDays how long a domain answer is reused
 * @param safeBrowsingKey optional Google Safe Browsing key; empty = check off (RF25)
 * @param safeBrowsingUrl the Safe Browsing lookup endpoint
 */
@Validated
@ConfigurationProperties("scamradar.link")
public record LinkProperties(
        boolean rdapEnabled,
        @NotNull URI registroBr,
        @NotNull URI ianaBootstrap,
        @NotNull Duration rdapTimeout,
        @Min(1) int cacheDays,
        String safeBrowsingKey,
        @NotNull URI safeBrowsingUrl) {

    public boolean safeBrowsingOn() {
        return safeBrowsingKey != null && !safeBrowsingKey.isBlank();
    }
}
