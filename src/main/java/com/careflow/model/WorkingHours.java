package com.careflow.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** The hours a doctor sees patients on one day of the week. */
public record WorkingHours(DayOfWeek day, LocalTime start, LocalTime end) {

    /** Whether the period {@code [from, to)} lies completely inside these working hours. */
    public boolean covers(LocalTime from, LocalTime to) {
        return !from.isBefore(start) && !to.isAfter(end) && from.isBefore(to);
    }
}
