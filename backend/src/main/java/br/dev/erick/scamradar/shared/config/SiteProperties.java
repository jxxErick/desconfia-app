package br.dev.erick.scamradar.shared.config;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** @param publicUrl the address people open (the tunnel URL when there is one); links in e-mails start with it */
@Validated
@ConfigurationProperties("scamradar.site")
public record SiteProperties(@NotNull URI publicUrl) {

    /** "https://desconfia.example/ajuda" for "/ajuda". */
    public String link(String path) {
        String base = publicUrl.toString();
        return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + path;
    }
}
