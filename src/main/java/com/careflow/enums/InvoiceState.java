package com.careflow.enums;

/** Payment state of an invoice, derived from its total and recorded payments. */
public enum InvoiceState {
    UNPAID("Unpaid"),
    PARTIALLY_PAID("Partially paid"),
    PAID("Paid");

    private final String label;

    InvoiceState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
