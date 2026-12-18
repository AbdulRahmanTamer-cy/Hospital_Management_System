package com.careflow.patterns.decorator;

import com.careflow.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Decorator pattern - the share of the bill paid directly by the patient's insurer. */
public final class InsuranceCoverageDecorator extends ChargeDecorator {

    private final BigDecimal coveragePercent;
    private final String provider;

    public InsuranceCoverageDecorator(InvoiceCharge wrapped, BigDecimal coveragePercent, String provider) {
        super(wrapped);
        this.coveragePercent = coveragePercent;
        this.provider = provider;
    }

    @Override
    protected BigDecimal delta(BigDecimal amountSoFar) {
        return Money.normalize(amountSoFar.multiply(coveragePercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)).negate();
    }

    @Override
    protected String label() {
        String who = provider == null || provider.isBlank() ? "Insurance" : provider;
        return who + " coverage (" + coveragePercent.stripTrailingZeros().toPlainString() + "%)";
    }
}
