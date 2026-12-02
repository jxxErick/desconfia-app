package br.dev.erick.scamradar.identity.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param rememberMeDays how long the phone stays signed in
 * @param secureCookies send the remember-me cookie only over HTTPS (on behind the tunnel)
 * @param inviteDays how long an invite link stays valid
 */
@Validated
@ConfigurationProperties("scamradar.identity")
public record IdentityProperties(
        @Min(1) int rememberMeDays,
        boolean secureCookies,
        @Min(1) int inviteDays) {}
