package com.careflow.patterns.decorator;

import com.careflow.common.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Decorator pattern - base decorator. Subclasses only decide how much to add or remove;
 * this class takes care of chaining and of recording the breakdown line.
 */
public abstract class ChargeDecorator implements InvoiceCharge {

    private final InvoiceCharge wrapped;

    protected ChargeDecorator(InvoiceCharge wrapped) {
        this.wrapped = wrapped;
    }

    /** Signed change this decorator applies to {@code amountSoFar} (negative for reductions). */
    protected abstract BigDecimal delta(BigDecimal amountSoFar);

    /** Label shown on the invoice breakdown. */
    protected abstract String label();

    @Override
    public final BigDecimal amount() {
        BigDecimal before = wrapped.amount();
        return Money.normalize(before.add(delta(before)).max(BigDecimal.ZERO));
    }

    @Override
    public final List<Adjustment> adjustments() {
        List<Adjustment> all = new ArrayList<>(wrapped.adjustments());
        all.add(new Adjustment(label(), Money.normalize(delta(wrapped.amount()))));
        return all;
    }
}
