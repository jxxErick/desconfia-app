package br.dev.erick.scamradar.payment.boleto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/** The 4-digit due date factor of a bank slip. */
public final class DueDateFactor {

    static final LocalDate FIRST_BASE = LocalDate.of(1997, 10, 7);
    // FEBRABAN restarted the factor at 1000 on 2025-02-22, after it reached 9999
    static final LocalDate SECOND_BASE = LocalDate.of(2025, 2, 22);
    private static final int RESTART = 1000;

    private DueDateFactor() {}

    /** The due date, or empty for factor 0 (no due date). A factor points to two dates; the closest to today wins. */
    public static Optional<LocalDate> resolve(int factor, LocalDate today) {
        if (factor <= 0) {
            return Optional.empty();
        }
        var firstCycle = FIRST_BASE.plusDays(factor);
        if (factor < RESTART) {
            return Optional.of(firstCycle);
        }
        var secondCycle = SECOND_BASE.plusDays(factor - (long) RESTART);
        return Optional.of(distance(today, firstCycle) <= distance(today, secondCycle) ? firstCycle : secondCycle);
    }

    /** The factor printed today on a slip due on the given date. */
    public static int of(LocalDate dueDate) {
        if (dueDate.isBefore(SECOND_BASE)) {
            return (int) ChronoUnit.DAYS.between(FIRST_BASE, dueDate);
        }
        return RESTART + (int) ChronoUnit.DAYS.between(SECOND_BASE, dueDate);
    }

    private static long distance(LocalDate a, LocalDate b) {
        return Math.abs(ChronoUnit.DAYS.between(a, b));
    }
}
