package com.careflow.enums;

/** What an invoice line charges for. */
public enum LineItemType {
    CONSULTATION("Consultation"),
    TEST("Medical test"),
    MEDICATION("Medication"),
    OTHER("Other");

    private final String label;

    LineItemType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
