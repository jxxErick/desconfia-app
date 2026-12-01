package br.dev.erick.scamradar.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.dev.erick.scamradar.identity.service.LoginAttempts;
import br.dev.erick.scamradar.shared.exception.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptsTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T15:00:00Z"));
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void locksAUserAfterFiveFailuresAndTellsHowLongToWait() {
        failTimes("mae", 5);

        assertThatThrownBy(() -> attempts.check("MAE"))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessage("Muitas tentativas de login. Tente de novo em 15 minutos.");
    }

    @Test
    void unlocksWhenTheWindowPasses() {
        failTimes("mae", 5);

        clock.advance(Duration.ofMinutes(15));

        assertThatCode(() -> attempts.check("mae")).doesNotThrowAnyException();
    }

    @Test
    void successClearsTheFailures() {
        failTimes("mae", 4);
        attempts.succeeded("mae");
        failTimes("mae", 4);

        assertThatCode(() -> attempts.check("mae")).doesNotThrowAnyException();
    }

    @Test
    void locksEveryoneAfterManyFailuresInTotal() {
        for (int user = 0; user < 30; user++) {
            attempts.failed("user" + user);
        }

        assertThatThrownBy(() -> attempts.check("someone-else")).isInstanceOf(TooManyRequestsException.class);
    }

    private void failTimes(String username, int times) {
        for (int i = 0; i < times; i++) {
            attempts.failed(username);
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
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
