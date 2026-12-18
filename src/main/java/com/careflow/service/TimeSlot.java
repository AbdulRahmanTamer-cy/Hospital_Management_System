package com.careflow.service;

import java.time.LocalTime;

/**
 * One bookable slot in a doctor's day.
 *
 * @param appointmentId the appointment occupying the slot, or {@code null} when free
 * @param past          whether the slot has already started (cannot be booked any more)
 */
public record TimeSlot(LocalTime start, LocalTime end, String appointmentId, boolean past) {

    public boolean isFree() {
        return appointmentId == null;
    }

    public boolean isBookable() {
        return isFree() && !past;
    }
}
