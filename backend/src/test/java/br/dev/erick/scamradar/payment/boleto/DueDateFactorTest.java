package br.dev.erick.scamradar.payment.boleto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DueDateFactorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @Test
    void factorThousandMeansTheRestartDayNowadays() {
        assertThat(DueDateFactor.resolve(1000, TODAY)).contains(LocalDate.of(2025, 2, 22));
    }

    @Test
    void factorThousandMeantJuly2000BackThen() {
        assertThat(DueDateFactor.resolve(1000, LocalDate.of(2000, 7, 1))).contains(LocalDate.of(2000, 7, 3));
    }

    @Test
    void lastFactorOfTheFirstCycle() {
        assertThat(DueDateFactor.resolve(9999, LocalDate.of(2025, 2, 1))).contains(LocalDate.of(2025, 2, 21));
    }

    @Test
    void readsTheFactorOfAPresentDayBoleto() {
        assertThat(DueDateFactor.resolve(1650, TODAY)).contains(LocalDate.of(2026, 12, 4));
        assertThat(DueDateFactor.of(LocalDate.of(2026, 12, 4))).isEqualTo(1650);
    }

    @Test
    void zeroMeansNoDueDate() {
        assertThat(DueDateFactor.resolve(0, TODAY)).isEmpty();
    }

    @Test
    void smallFactorsOnlyExistInTheFirstCycle() {
        assertThat(DueDateFactor.resolve(1, TODAY)).contains(LocalDate.of(1997, 10, 8));
    }
}
