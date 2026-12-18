package com.careflow.enums;

/** Inventory level of a medication compared with its reorder threshold. */
public enum StockStatus {
    IN_STOCK("In stock"),
    LOW_STOCK("Low stock"),
    OUT_OF_STOCK("Out of stock");

    private final String label;

    StockStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static StockStatus of(int quantity, int reorderThreshold) {
        if (quantity <= 0) {
            return OUT_OF_STOCK;
        }
        return quantity <= reorderThreshold ? LOW_STOCK : IN_STOCK;
    }
}
