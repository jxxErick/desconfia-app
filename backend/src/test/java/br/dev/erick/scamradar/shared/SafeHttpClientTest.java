package br.dev.erick.scamradar.shared;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.shared.http.AddressPolicy;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** RF27: a user-supplied URL never receives a GET, and internal addresses are never reached. */
class SafeHttpClientTest {

    private final List<String> methodsSeen = new CopyOnWriteArrayList<>();
    private HttpServer trap;

    @BeforeEach
    void startTrap() throws IOException {
        trap = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        trap.createContext("/", exchange -> {
            methodsSeen.add(exchange.getRequestMethod());
            exchange.getResponseHeaders().add("Location", "https://golpe.example/pagar");
            exchange.sendResponseHeaders(301, -1);
            exchange.close();
        });
        trap.start();
    }

    @AfterEach
    void stopTrap() {
        trap.stop(0);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://127.0.0.1/",
                "http://localhost/",
                "http://10.0.0.8/admin",
                "http://192.168.0.1/",
                "http://169.254.169.254/latest/meta-data",
                "http://100.64.1.1/",
                "http://[::1]/",
                "http://0.0.0.0/"
            })
    void blocksInternalAddressesBeforeConnecting(String url) {
        var client = new SafeHttpClient();

        assertThat(client.head(URI.create(url))).isInstanceOf(HeadOutcome.Blocked.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://example.com/file", "file:///etc/passwd", "http://user:pass@example.com/"})
    void blocksUnsupportedShapes(String url) {
        var client = new SafeHttpClient();

        assertThat(client.head(URI.create(url))).isInstanceOf(HeadOutcome.Blocked.class);
    }

    @Test
    void reportsRedirectsWithoutFollowingThemAndNeverSendsGet() {
        var client = new SafeHttpClient(AddressPolicy.allowingLoopback());

        var outcome =
                client.head(URI.create("http://127.0.0.1:" + trap.getAddress().getPort() + "/x"));

        assertThat(outcome).isEqualTo(new HeadOutcome.Reached(301, Optional.of("https://golpe.example/pagar")));
        assertThat(methodsSeen).containsExactly("HEAD");
    }

    @Test
    void reportsUnreachableHosts() {
        var client = new SafeHttpClient(AddressPolicy.allowingLoopback());
        int closedPort = trap.getAddress().getPort();
        trap.stop(0);

        assertThat(client.head(URI.create("http://127.0.0.1:" + closedPort + "/")))
                .isInstanceOf(HeadOutcome.Unreachable.class);
    }
}
