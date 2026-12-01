package br.dev.erick.scamradar.shared;

import br.dev.erick.scamradar.shared.http.AddressPolicy;
import br.dev.erick.scamradar.shared.http.GuardedDnsResolver;
import br.dev.erick.scamradar.shared.http.GuardedDnsResolver.BlockedAddressException;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.apache.hc.client5.http.classic.methods.HttpHead;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.util.Timeout;
import org.springframework.stereotype.Component;

/**
 * The only way to touch an address that came from a user (docs/02-design.md §8): http/https only, public IPs only
 * (checked at connect time), no redirects, no body, 3 s timeouts. Suspicious pages are never opened with GET.
 */
@Component
public class SafeHttpClient implements AutoCloseable {

    private static final Timeout TIMEOUT = Timeout.of(Duration.ofSeconds(3));
    private static final Set<String> SCHEMES = Set.of("http", "https");

    private final CloseableHttpClient client;

    public SafeHttpClient() {
        this(AddressPolicy.PUBLIC_ONLY);
    }

    SafeHttpClient(AddressPolicy policy) {
        var connections = PoolingHttpClientConnectionManagerBuilder.create()
                .setDnsResolver(new GuardedDnsResolver(policy))
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(TIMEOUT)
                        .setSocketTimeout(TIMEOUT)
                        .build())
                .build();
        this.client = HttpClients.custom()
                .setConnectionManager(connections)
                .setDefaultRequestConfig(
                        RequestConfig.custom().setResponseTimeout(TIMEOUT).build())
                .disableRedirectHandling()
                .disableAutomaticRetries()
                .disableCookieManagement()
                .disableAuthCaching()
                .setUserAgent("Desconfia/1.0 (link check, HEAD only)")
                .build();
    }

    public HeadOutcome head(URI url) {
        Optional<String> problem = shapeProblem(url);
        if (problem.isPresent()) {
            return new HeadOutcome.Blocked(problem.get());
        }
        try {
            return client.execute(
                    new HttpHead(url),
                    response -> new HeadOutcome.Reached(
                            response.getCode(),
                            Optional.ofNullable(response.getFirstHeader(HttpHeaders.LOCATION))
                                    .map(Header::getValue)));
        } catch (BlockedAddressException e) {
            return new HeadOutcome.Blocked("endereço interno");
        } catch (IOException e) {
            return new HeadOutcome.Unreachable(e.getClass().getSimpleName());
        }
    }

    private static Optional<String> shapeProblem(URI url) {
        String scheme = url.getScheme();
        if (scheme == null || !SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            return Optional.of("só http e https");
        }
        if (url.getHost() == null) {
            return Optional.of("sem endereço");
        }
        if (url.getRawUserInfo() != null) {
            return Optional.of("usuário e senha no link");
        }
        return Optional.empty();
    }

    @Override
    public void close() throws IOException {
        client.close();
    }
}
