package br.dev.erick.scamradar;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** Tests run on 01/12/2026 at noon, Brasília. */
    public static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    }

    @Bean
    @Primary
    Clock testClock() {
        return Clock.fixed(NOW, ZONE);
    }
}
