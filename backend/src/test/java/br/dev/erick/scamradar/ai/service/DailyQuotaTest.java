package br.dev.erick.scamradar.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DailyQuotaTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Test
    void countsTheCallsOfTheDayAndStopsAtTheLimit() {
        var quota = new DailyQuota(
                Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), SAO_PAULO),
                ClaudeCodeClientTest.properties("token", "", 2));

        assertThat(quota.tryTake()).isTrue();
        assertThat(quota.tryTake()).isTrue();
        assertThat(quota.tryTake()).isFalse();
        assertThat(quota.used()).isEqualTo(2);
        assertThat(quota.hasRoom()).isFalse();
    }

    @Test
    void startsOverAtMidnightInBrazil() {
        var clock = new MovingClock(Instant.parse("2026-12-05T02:30:00Z")); // 23:30 in São Paulo
        var quota = new DailyQuota(clock, ClaudeCodeClientTest.properties("token", "", 1));
        quota.tryTake();

        clock.advance(Duration.ofMinutes(20));
        assertThat(quota.hasRoom()).isFalse();
        clock.advance(Duration.ofMinutes(20));

        assertThat(quota.hasRoom()).isTrue();
        assertThat(quota.used()).isZero();
    }

    private static final class MovingClock extends Clock {

        private Instant now;

        MovingClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return SAO_PAULO;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
