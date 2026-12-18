package com.careflow.model;

import com.careflow.enums.LineItemType;

import java.math.BigDecimal;

/** A single billable item on an invoice. */
public record InvoiceLine(LineItemType type, String description, int quantity, BigDecimal unitPrice) {

    public BigDecimal total() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
