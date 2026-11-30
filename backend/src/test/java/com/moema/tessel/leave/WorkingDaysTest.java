package com.moema.tessel.leave;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;

class WorkingDaysTest {

    // Monday 7 December 2026
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    @Test
    void countsMondayToFriday() {
        assertThat(WorkingDays.count(MONDAY, MONDAY.plusDays(4), Set.of())).isEqualTo(5);
    }

    @Test
    void skipsWeekends() {
        // Monday to the next Monday = 6 working days
        assertThat(WorkingDays.count(MONDAY, MONDAY.plusDays(7), Set.of())).isEqualTo(6);
    }

    @Test
    void skipsPublicHolidays() {
        LocalDate wednesday = MONDAY.plusDays(2);
        assertThat(WorkingDays.count(MONDAY, MONDAY.plusDays(4), Set.of(wednesday))).isEqualTo(4);
    }

    @Test
    void oneDayCountsAsOne() {
        assertThat(WorkingDays.count(MONDAY, MONDAY, Set.of())).isEqualTo(1);
    }

    @Test
    void weekendOnlyIsZero() {
        LocalDate saturday = MONDAY.plusDays(5);
        assertThat(WorkingDays.count(saturday, saturday.plusDays(1), Set.of())).isZero();
    }

    @Test
    void endBeforeStartIsZero() {
        assertThat(WorkingDays.count(MONDAY, MONDAY.minusDays(1), Set.of())).isZero();
    }
}
