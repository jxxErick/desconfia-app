package br.dev.erick.scamradar.link.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RdapBootstrapTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void prefersHttpsAndAddsTheMissingSlash() {
        var servers = RdapService.parseBootstrap(JSON.readTree("""
                {"services": [
                  [["com", "NET"], ["http://rdap.example/com/", "https://rdap.example/com"]],
                  [["online"], ["http://rdap.online.example/"]],
                  [["zzz"], ["ftp://nope.example/"]]]}
                """));

        assertThat(servers)
                .containsEntry("com", URI.create("https://rdap.example/com/"))
                .containsEntry("net", URI.create("https://rdap.example/com/"))
                .containsEntry("online", URI.create("http://rdap.online.example/"))
                .doesNotContainKey("zzz");
    }

    @Test
    void readsOnlyTheRegistrationEvent() {
        var answer = JSON.readTree("""
                {"events": [
                  {"eventAction": "expiration", "eventDate": "2027-01-01T00:00:00Z"},
                  {"eventAction": "registration", "eventDate": "2026-11-30T08:00:00-03:00"}]}
                """);

        assertThat(RdapService.registration(answer)).isEqualTo(Instant.parse("2026-11-30T11:00:00Z"));
        assertThat(RdapService.registration(JSON.readTree("{\"events\": []}"))).isNull();
        assertThat(RdapService.registration(JSON.readTree("""
                        {"events": [{"eventAction": "registration", "eventDate": "ontem"}]}
                        """))).isNull();
    }
}
