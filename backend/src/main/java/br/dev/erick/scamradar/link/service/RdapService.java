package br.dev.erick.scamradar.link.service;

import br.dev.erick.scamradar.link.config.LinkProperties;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.model.RdapStatus;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * Registration date by RDAP (RFC 9083): registro.br for .br, the server the IANA bootstrap lists for the rest
 * (RF22). Only the domain name is sent, and only to these registries: the link itself is never opened (RF27).
 */
@Service
public class RdapService implements DomainRegistry {

    private static final Logger log = LoggerFactory.getLogger(RdapService.class);
    private static final Duration BOOTSTRAP_TTL = Duration.ofHours(24);
    private static final String BR = "br";

    private final LinkProperties properties;
    private final RestClient http;
    private final Clock clock;
    private volatile Map<String, URI> serversByTld = Map.of();
    private volatile Instant bootstrapLoadedAt = Instant.EPOCH;

    public RdapService(LinkProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(properties.rdapTimeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build());
        requests.setReadTimeout(properties.rdapTimeout());
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    @Override
    @Retryable(maxRetries = 1, delay = 150, includes = ResourceAccessException.class)
    @ConcurrencyLimit(4)
    public RdapAnswer lookup(String registrableDomain) {
        String domain = registrableDomain.toLowerCase(Locale.ROOT);
        Optional<URI> server = serverFor(domain);
        if (server.isEmpty()) {
            return RdapAnswer.unknown();
        }
        URI query = server.get().resolve("domain/" + domain);
        try {
            JsonNode answer = http.get().uri(query).retrieve().body(JsonNode.class);
            return new RdapAnswer(
                    RdapStatus.FOUND,
                    answer == null ? null : registration(answer),
                    server.get().getHost());
        } catch (HttpClientErrorException.NotFound e) {
            return RdapAnswer.notFound(server.get().getHost());
        }
    }

    private Optional<URI> serverFor(String domain) {
        String tld = domain.substring(domain.lastIndexOf('.') + 1);
        if (BR.equals(tld)) {
            return Optional.of(properties.registroBr());
        }
        return Optional.ofNullable(bootstrap().get(tld));
    }

    private Map<String, URI> bootstrap() {
        Instant now = clock.instant();
        if (!serversByTld.isEmpty() && bootstrapLoadedAt.plus(BOOTSTRAP_TTL).isAfter(now)) {
            return serversByTld;
        }
        try {
            JsonNode services =
                    http.get().uri(properties.ianaBootstrap()).retrieve().body(JsonNode.class);
            if (services != null) {
                serversByTld = parseBootstrap(services);
                bootstrapLoadedAt = now;
            }
        } catch (RestClientException e) {
            log.warn("RDAP bootstrap unavailable: {}", e.getClass().getSimpleName());
        }
        return serversByTld;
    }

    /** {"services": [[["com", "net"], ["https://rdap.verisign.com/com/v1/"]], ...]} */
    static Map<String, URI> parseBootstrap(JsonNode bootstrap) {
        Map<String, URI> servers = new HashMap<>();
        for (JsonNode service : bootstrap.path("services")) {
            String address = preferHttps(service.path(1));
            if (address == null) {
                continue;
            }
            URI base = URI.create(address.endsWith("/") ? address : address + "/");
            for (JsonNode tld : service.path(0)) {
                servers.put(tld.asString().toLowerCase(Locale.ROOT), base);
            }
        }
        return Map.copyOf(servers);
    }

    // RFC 9224: a server may be listed by http and https; use https whenever it is there
    private static @Nullable String preferHttps(JsonNode urls) {
        String plain = null;
        for (JsonNode url : urls) {
            String address = url.asString();
            if (address.startsWith("https://")) {
                return address;
            }
            if (plain == null && address.startsWith("http://")) {
                plain = address;
            }
        }
        return plain;
    }

    /** The "registration" event of the answer. */
    static @Nullable Instant registration(JsonNode answer) {
        for (JsonNode event : answer.path("events")) {
            if ("registration".equals(event.path("eventAction").asString())) {
                try {
                    return OffsetDateTime.parse(event.path("eventDate").asString())
                            .toInstant();
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        }
        return null;
    }
}
