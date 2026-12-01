package br.dev.erick.scamradar.payment.bank;

import br.dev.erick.scamradar.payment.config.BankProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Downloads the Central Bank list once a week; a bad or partial download keeps the current list. */
@Component
@ConditionalOnBooleanProperty(name = "scamradar.jobs.enabled", matchIfMissing = true)
public class BankDirectoryRefresher {

    private static final Logger log = LoggerFactory.getLogger(BankDirectoryRefresher.class);

    private final BankDirectory directory;
    private final BankProperties properties;
    private final RestClient http;

    public BankDirectoryRefresher(BankDirectory directory, BankProperties properties) {
        this.directory = directory;
        this.properties = properties;
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build());
        requests.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "P7D")
    public void refresh() {
        try {
            String csv = http.get().uri(properties.sourceUrl()).retrieve().body(String.class);
            if (csv == null || ParticipantsCsv.parse(csv).size() < properties.minimumBanks()) {
                log.warn("Bank directory refresh skipped: unexpected file");
                return;
            }
            directory.replace(csv);
        } catch (RestClientException e) {
            log.warn("Bank directory refresh failed: {}", e.getClass().getSimpleName());
        }
    }
}
