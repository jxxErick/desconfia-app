package br.dev.erick.scamradar.identity.service;

import br.dev.erick.scamradar.shared.exception.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Login rate limit: failures per username and in total, inside a sliding window (kept in memory). */
@Component
public class LoginAttempts {

    static final Duration WINDOW = Duration.ofMinutes(15);
    static final int MAX_PER_USER = 5;
    static final int MAX_TOTAL = 30;
    private static final String TOTAL = "*";

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Throws 429 while the username (or the whole login) is locked. */
    public void check(String username) {
        Instant now = clock.instant();
        long waitSeconds = Math.max(waitSeconds(key(username), MAX_PER_USER, now), waitSeconds(TOTAL, MAX_TOTAL, now));
        if (waitSeconds > 0) {
            long minutes = Math.max(1, (waitSeconds + 59) / 60);
            throw new TooManyRequestsException(
                    "Muitas tentativas de login. Tente de novo em " + minutes
                            + (minutes == 1 ? " minuto." : " minutos."),
                    waitSeconds);
        }
    }

    public void failed(String username) {
        Instant now = clock.instant();
        record(key(username), now);
        record(TOTAL, now);
    }

    public void succeeded(String username) {
        failures.remove(key(username));
    }

    private void record(String key, Instant now) {
        Deque<Instant> attempts = failures.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts, now);
            attempts.addLast(now);
        }
    }

    /** Seconds until the oldest failure leaves the window when the limit is reached; 0 otherwise. */
    private long waitSeconds(String key, int max, Instant now) {
        Deque<Instant> attempts = failures.get(key);
        if (attempts == null) {
            return 0;
        }
        synchronized (attempts) {
            prune(attempts, now);
            Instant oldest = attempts.peekFirst();
            if (attempts.size() < max || oldest == null) {
                return 0;
            }
            return Math.max(1, Duration.between(now, oldest.plus(WINDOW)).toSeconds());
        }
    }

    private static void prune(Deque<Instant> attempts, Instant now) {
        Instant oldest = attempts.peekFirst();
        while (oldest != null && !oldest.plus(WINDOW).isAfter(now)) {
            attempts.pollFirst();
            oldest = attempts.peekFirst();
        }
    }

    private static String key(String username) {
        return "u:" + username.trim().toLowerCase(Locale.ROOT);
    }
}
