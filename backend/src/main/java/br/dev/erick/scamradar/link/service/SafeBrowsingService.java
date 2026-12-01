package br.dev.erick.scamradar.link.service;

import br.dev.erick.scamradar.link.config.LinkProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Google Safe Browsing lookup (RF25), only when a key is configured. The links themselves go to Google, so it is
 * opt-in and said on the screen (RNF01).
 */
@Service
public class SafeBrowsingService implements UrlReputation {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final LinkProperties properties;
    private final RestClient http;

    public SafeBrowsingService(LinkProperties properties) {
        this.properties = properties;
        var requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
        requests.setReadTimeout(TIMEOUT);
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    @Override
    public boolean isOn() {
        return properties.safeBrowsingOn();
    }

    @Override
    public List<String> flagged(List<String> urls) {
        if (!isOn() || urls.isEmpty()) {
            return List.of();
        }
        URI endpoint = UriComponentsBuilder.fromUri(properties.safeBrowsingUrl())
                .queryParam("key", properties.safeBrowsingKey())
                .build()
                .toUri();
        JsonNode answer = http.post()
                .uri(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request(urls))
                .retrieve()
                .body(JsonNode.class);
        var flagged = new ArrayList<String>();
        if (answer != null) {
            answer.path("matches")
                    .forEach(match ->
                            flagged.add(match.path("threat").path("url").asString()));
        }
        return List.copyOf(flagged);
    }

    private static Map<String, Object> request(List<String> urls) {
        return Map.of(
                "client",
                Map.of("clientId", "desconfia", "clientVersion", "1.0"),
                "threatInfo",
                Map.of(
                        "threatTypes", List.of("MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"),
                        "platformTypes", List.of("ANY_PLATFORM"),
                        "threatEntryTypes", List.of("URL"),
                        "threatEntries",
                                urls.stream().map(url -> Map.of("url", url)).toList()));
    }
}
