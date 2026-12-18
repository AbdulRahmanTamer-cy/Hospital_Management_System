package com.careflow.patterns.decorator;

import java.math.BigDecimal;
import java.util.List;

/**
 * <b>Decorator pattern</b> - component interface.
 *
 * <p>An invoice amount starts as the sum of its line items and is then wrapped by any number of
 * adjustments (discount, insurance coverage, surcharge...). Each wrapper changes the amount and
 * adds one line to the breakdown shown on the invoice. New kinds of adjustment can be added as new
 * decorators without changing the {@code Invoice} class.</p>
 */
public interface InvoiceCharge {

    /** Amount the patient owes after this component is applied. */
    BigDecimal amount();

    /** Ordered list of adjustments applied so far, for display on the invoice. */
    List<Adjustment> adjustments();

    /** One step of the invoice calculation, e.g. "Discount (10%)" and {@code -50.00}. */
    record Adjustment(String label, BigDecimal delta) {
    }
}
