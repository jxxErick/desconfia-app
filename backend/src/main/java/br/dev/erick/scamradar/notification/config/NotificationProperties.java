package br.dev.erick.scamradar.notification.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param emailEnabled sends e-mails through spring.mail.* (MAIL_HOST, MAIL_USERNAME...); off by default
 * @param from the sender shown in the e-mail
 */
@Validated
@ConfigurationProperties("scamradar.notification")
public record NotificationProperties(
        boolean emailEnabled, @NotBlank String from) {}
