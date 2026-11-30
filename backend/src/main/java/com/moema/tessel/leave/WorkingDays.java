package com.moema.tessel.leave;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/**
 * Counts the days off a request really costs: Monday to Friday, minus public holidays.
 * (When shifts arrive in Sprint 5, this will count scheduled shifts instead.)
 */
public final class WorkingDays {

    private WorkingDays() {
    }

    public static int count(LocalDate start, LocalDate end, Set<LocalDate> holidays) {
        if (end.isBefore(start)) {
            return 0;
        }
        int days = 0;
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            DayOfWeek weekday = day.getDayOfWeek();
            boolean weekend = weekday == DayOfWeek.SATURDAY || weekday == DayOfWeek.SUNDAY;
            if (!weekend && !holidays.contains(day)) {
                days++;
            }
        }
        return days;
    }
}
