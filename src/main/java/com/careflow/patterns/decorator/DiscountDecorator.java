package com.careflow.patterns.decorator;

import com.careflow.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Decorator pattern - removes a percentage of the amount (staff, senior or goodwill discount). */
public final class DiscountDecorator extends ChargeDecorator {

    private final BigDecimal percent;

    public DiscountDecorator(InvoiceCharge wrapped, BigDecimal percent) {
        super(wrapped);
        this.percent = percent;
    }

    @Override
    protected BigDecimal delta(BigDecimal amountSoFar) {
        return Money.normalize(amountSoFar.multiply(percent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP))
                .negate();
    }

    @Override
    protected String label() {
        return "Discount (" + percent.stripTrailingZeros().toPlainString() + "%)";
    }
}
