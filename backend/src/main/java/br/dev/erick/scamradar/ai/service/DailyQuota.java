package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.config.AiProperties;
import java.time.Clock;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Calls to the AI today, counted when each call starts (a failed call counts too). Kept in memory: a restart starts
 * the day over, which is fine for a guard against loops.
 */
@Component
public class DailyQuota {

    private final Clock clock;
    private final int limit;
    private @Nullable LocalDate day;
    private int used;

    public DailyQuota(Clock clock, AiProperties properties) {
        this.clock = clock;
        this.limit = properties.dailyLimit();
    }

    /** Takes one call from today's limit; false when there is none left. */
    public synchronized boolean tryTake() {
        startTheDay();
        if (used >= limit) {
            return false;
        }
        used++;
        return true;
    }

    public synchronized boolean hasRoom() {
        startTheDay();
        return used < limit;
    }

    public synchronized int used() {
        startTheDay();
        return used;
    }

    public int limit() {
        return limit;
    }

    private void startTheDay() {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
    }
}
