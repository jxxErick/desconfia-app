package br.dev.erick.scamradar.link;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.link.config.LinkProperties;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.model.RdapStatus;
import br.dev.erick.scamradar.link.repository.DomainInfoRepository;
import br.dev.erick.scamradar.link.service.DomainAgeService;
import br.dev.erick.scamradar.link.service.RdapService;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RdapAndCacheTest {

    private static LinkProperties properties(FakeRegistry registry, boolean enabled) {
        return new LinkProperties(
                enabled,
                registry.base("/registro/"),
                registry.base("/bootstrap/dns.json"),
                Duration.ofSeconds(2),
                7,
                "",
                URI.create("http://127.0.0.1:9/unused"));
    }

    @Nested
    class Rdap {

        private final FakeRegistry registry = new FakeRegistry();
        private final RdapService rdap = new RdapService(properties(registry, true), Clock.systemUTC());

        @AfterEach
        void stop() {
            registry.close();
        }

        @Test
        void asksRegistroBrForBrazilianDomains() {
            registry.registered("/registro/domain/golpe.com.br", "2026-11-28T12:00:00Z");

            RdapAnswer answer = rdap.lookup("golpe.com.br");

            assertThat(answer.status()).isEqualTo(RdapStatus.FOUND);
            assertThat(answer.registeredAt()).isEqualTo(Instant.parse("2026-11-28T12:00:00Z"));
            assertThat(registry.requests()).containsExactly("GET /registro/domain/golpe.com.br");
        }

        @Test
        void findsTheServerOfOtherDomainsInTheIanaBootstrap() {
            registry.bootstrap("online", "/online-rdap/");
            registry.registered("/online-rdap/domain/caixa-atualizacao.online", "2026-11-30T08:00:00+00:00");

            RdapAnswer answer = rdap.lookup("caixa-atualizacao.online");

            assertThat(answer.registeredAt()).isEqualTo(Instant.parse("2026-11-30T08:00:00Z"));
        }

        @Test
        void saysNotFoundWhenTheRegistryDoesNotKnowTheDomain() {
            assertThat(rdap.lookup("inexistente.com.br").status()).isEqualTo(RdapStatus.NOT_FOUND);
        }

        @Test
        void saysUnknownWhenNoServerHandlesTheTopLevelDomain() {
            registry.bootstrap("online", "/online-rdap/");

            assertThat(rdap.lookup("algo.zzz").status()).isEqualTo(RdapStatus.UNKNOWN);
        }
    }

    @Nested
    @IntegrationTest
    class Cache {

        @Autowired
        DomainInfoRepository repository;

        @Autowired
        Clock clock;

        private final FakeRegistry registry = new FakeRegistry();

        @AfterEach
        void stop() {
            registry.close();
        }

        @Test
        void asksOnceAndReusesTheAnswerForAWeek() {
            var calls = new AtomicInteger();
            var service = new DomainAgeService(
                    repository,
                    domain -> {
                        calls.incrementAndGet();
                        return new RdapAnswer(RdapStatus.FOUND, Instant.parse("2026-11-20T00:00:00Z"), "rdap.test");
                    },
                    properties(registry, true),
                    clock);

            service.lookup("golpe.com.br");
            var second = service.lookup("golpe.com.br");

            assertThat(calls).hasValue(1);
            assertThat(second).get().extracting(RdapAnswer::status).isEqualTo(RdapStatus.FOUND);
        }

        @Test
        void staysOfflineWhenRdapIsOff() {
            var service = new DomainAgeService(
                    repository,
                    domain -> {
                        throw new AssertionError("must not be called");
                    },
                    properties(registry, false),
                    clock);

            assertThat(service.lookup("golpe.com.br")).isEmpty();
        }
    }
}
