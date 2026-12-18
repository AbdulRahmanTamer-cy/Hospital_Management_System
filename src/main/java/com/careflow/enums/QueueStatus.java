package com.careflow.enums;

/** Status of a queue token from check-in until the patient leaves the queue. */
public enum QueueStatus {
    WAITING("Waiting"),
    CALLED("Called"),
    IN_CONSULTATION("In consultation"),
    DONE("Done"),
    NO_SHOW("No-show");

    private final String label;

    QueueStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Tokens that are still physically in the waiting area or with a doctor. */
    public boolean isActive() {
        return this == WAITING || this == CALLED || this == IN_CONSULTATION;
    }
}
