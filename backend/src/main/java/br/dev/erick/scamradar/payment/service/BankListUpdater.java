package br.dev.erick.scamradar.payment.service;

import br.dev.erick.scamradar.payment.config.BankProperties;
import br.dev.erick.scamradar.payment.parser.ParticipantsCsv;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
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
public class BankListUpdater {

    private static final Logger log = LoggerFactory.getLogger(BankListUpdater.class);

    private final BankService banks;
    private final BankProperties properties;
    private final RestClient http;

    public BankListUpdater(BankService banks, BankProperties properties) {
        this.banks = banks;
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
            // the file is UTF-8; as a String with no charset in the answer, Spring would read it as ISO-8859-1
            byte[] body = http.get().uri(properties.sourceUrl()).retrieve().body(byte[].class);
            String csv = body == null ? null : new String(body, StandardCharsets.UTF_8);
            if (csv == null || ParticipantsCsv.parse(csv).size() < properties.minimumBanks()) {
                log.warn("Bank list refresh skipped: unexpected file");
                return;
            }
            banks.replace(csv);
        } catch (RestClientException e) {
            log.warn("Bank list refresh failed: {}", e.getClass().getSimpleName());
        }
    }
}
