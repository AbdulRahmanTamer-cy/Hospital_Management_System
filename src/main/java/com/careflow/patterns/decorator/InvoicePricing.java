package com.careflow.patterns.decorator;

import com.careflow.model.Invoice;

import java.math.BigDecimal;

/** Assembles the decorator chain for an invoice: subtotal, then discount, then insurance. */
public final class InvoicePricing {

    private InvoicePricing() {
    }

    public static InvoiceCharge of(Invoice invoice) {
        InvoiceCharge charge = new LineItemsCharge(invoice.getLines());
        if (isSet(invoice.getDiscountPercent())) {
            charge = new DiscountDecorator(charge, invoice.getDiscountPercent());
        }
        if (isSet(invoice.getInsuranceCoveragePercent())) {
            charge = new InsuranceCoverageDecorator(charge, invoice.getInsuranceCoveragePercent(),
                    invoice.getInsuranceProvider());
        }
        return charge;
    }

    private static boolean isSet(BigDecimal percent) {
        return percent != null && percent.signum() > 0;
    }
}
