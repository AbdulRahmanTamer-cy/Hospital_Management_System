package com.careflow.enums;

/** Ways a patient can settle an invoice. */
public enum PaymentMethod {
    CASH("Cash"),
    CARD("Card"),
    INSURANCE("Insurance"),
    BANK_TRANSFER("Bank transfer");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
