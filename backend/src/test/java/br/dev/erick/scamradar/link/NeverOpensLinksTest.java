package br.dev.erick.scamradar.link;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.link.config.LinkProperties;
import br.dev.erick.scamradar.link.detector.DomainAgeDetector;
import br.dev.erick.scamradar.link.detector.FakeGovDetector;
import br.dev.erick.scamradar.link.detector.FlaggedLinkDetector;
import br.dev.erick.scamradar.link.detector.FreeHostingDetector;
import br.dev.erick.scamradar.link.detector.LookalikeDomainDetector;
import br.dev.erick.scamradar.link.detector.PlainHttpDetector;
import br.dev.erick.scamradar.link.detector.PunycodeDetector;
import br.dev.erick.scamradar.link.detector.RawIpDetector;
import br.dev.erick.scamradar.link.detector.RiskyTldDetector;
import br.dev.erick.scamradar.link.detector.ShortenerDetector;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.service.DomainAgeService;
import br.dev.erick.scamradar.link.service.LinkInspector;
import br.dev.erick.scamradar.link.service.RdapService;
import br.dev.erick.scamradar.link.service.SafeBrowsingService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

/** RF27: a suspicious link is never opened. Every link detector runs against a trap that records any request. */
class NeverOpensLinksTest {

    @Test
    void noLinkDetectorTouchesTheSuspiciousSite() throws IOException {
        List<String> trapHits = new CopyOnWriteArrayList<>();
        HttpServer trap = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        trap.createContext("/", exchange -> {
            trapHits.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        trap.start();
        try (FakeRegistry registry = new FakeRegistry()) {
            String link = "http://127.0.0.1:" + trap.getAddress().getPort() + "/itau/login";
            var properties = new LinkProperties(
                    true,
                    registry.base("/registro/"),
                    registry.base("/bootstrap/dns.json"),
                    Duration.ofSeconds(1),
                    7,
                    "fake-key",
                    registry.base("/safebrowsing"));
            var inspector = new LinkInspector(Brands.catalog());
            var rdap = new RdapService(properties, Clock.systemUTC());
            DomainAgeService ages = new DomainAgeService(null, rdap, properties, Clock.systemUTC()) {
                @Override
                public Optional<RdapAnswer> lookup(String domain) {
                    return Optional.of(rdap.lookup(domain));
                }
            };
            List<SignalDetector> detectors = List.of(
                    new LookalikeDomainDetector(inspector),
                    new PunycodeDetector(inspector),
                    new ShortenerDetector(inspector),
                    new RiskyTldDetector(inspector),
                    new RawIpDetector(inspector),
                    new PlainHttpDetector(inspector),
                    new FreeHostingDetector(inspector),
                    new FakeGovDetector(inspector),
                    new DomainAgeDetector(inspector, ages, Clock.systemUTC()),
                    new FlaggedLinkDetector(inspector, new SafeBrowsingService(properties)));
            var evidence = Evidence.of("Seu acesso será bloqueado, entre em " + link + " agora");

            for (SignalDetector detector : detectors) {
                if (detector.supports(evidence)) {
                    try {
                        detector.detect(evidence);
                    } catch (RuntimeException e) {
                        // the fake Safe Browsing answers 404; what matters is where requests went
                    }
                }
            }

            assertThat(trapHits).isEmpty();
            assertThat(registry.requests()).allMatch(request -> !request.contains("/itau/login"));
            assertThat(URI.create(link).getPort()).isEqualTo(trap.getAddress().getPort());
        } finally {
            trap.stop(0);
        }
    }
}
