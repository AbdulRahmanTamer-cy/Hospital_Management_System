package com.careflow.enums;

/** Fulfilment status of a prescription at the pharmacy. */
public enum PrescriptionStatus {
    PENDING("Pending"),
    PARTIALLY_DISPENSED("Partially dispensed"),
    DISPENSED("Dispensed"),
    REJECTED("Rejected");

    private final String label;

    PrescriptionStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isOpen() {
        return this == PENDING || this == PARTIALLY_DISPENSED;
    }
}
