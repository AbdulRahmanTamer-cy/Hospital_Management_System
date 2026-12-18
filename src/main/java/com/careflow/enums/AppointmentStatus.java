package com.careflow.enums;

/** Lifecycle of an appointment. Allowed transitions are enforced by the State pattern. */
public enum AppointmentStatus {
    BOOKED("Booked"),
    CHECKED_IN("Checked in"),
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No-show");

    private final String label;

    AppointmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Active appointments still occupy their time slot. */
    public boolean occupiesSlot() {
        return this != CANCELLED && this != NO_SHOW;
    }

    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED || this == NO_SHOW;
    }
}
