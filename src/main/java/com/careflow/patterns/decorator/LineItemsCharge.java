package com.careflow.patterns.decorator;

import com.careflow.common.Money;
import com.careflow.model.InvoiceLine;

import java.math.BigDecimal;
import java.util.List;

/** Decorator pattern - concrete component: the plain subtotal of the invoice lines. */
public final class LineItemsCharge implements InvoiceCharge {

    private final List<InvoiceLine> lines;

    public LineItemsCharge(List<InvoiceLine> lines) {
        this.lines = List.copyOf(lines);
    }

    @Override
    public BigDecimal amount() {
        return Money.normalize(lines.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Override
    public List<Adjustment> adjustments() {
        return List.of();
    }
}
