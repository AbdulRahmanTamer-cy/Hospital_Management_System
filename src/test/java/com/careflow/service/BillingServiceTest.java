package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.LineItemType;
import com.careflow.enums.PaymentMethod;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Patient;
import com.careflow.patterns.decorator.InvoiceCharge;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillingServiceTest {

    private TestHospital h;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
        Patient mona = h.patient("Mona Hassan");
        h.as("accountant");
        invoice = ok(h.app.billing().createManual(mona.getId(), "Physiotherapy",
                List.of(new InvoiceLine(LineItemType.OTHER, "Session", 4, new BigDecimal("250.00")))));
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    private Invoice reload() {
        return h.app.billing().find(invoice.getId()).orElseThrow();
    }

    private Result<Invoice> pay(String amount) {
        return h.app.billing().recordPayment(invoice.getId(), money(amount), PaymentMethod.CASH, "");
    }

    @Test
    void newInvoiceIsUnpaid() {
        assertEquals(0, money("1000.00").compareTo(invoice.getTotal()));
        assertEquals(InvoiceState.UNPAID, invoice.getState());
    }

    @Test
    void paymentOfExactlyTheBalanceSettlesTheInvoice() {
        ok(pay("1000.00"));

        assertEquals(InvoiceState.PAID, reload().getState());
        assertEquals(0, reload().getBalance().signum());
        assertTrue(pay("1.00").isFailure(), "nothing more can be paid on a settled invoice");
    }

    @Test
    void partialPaymentsAddUp() {
        ok(pay("400.00"));
        assertEquals(InvoiceState.PARTIALLY_PAID, reload().getState());

        ok(pay("599.99"));
        assertEquals(0, money("0.01").compareTo(reload().getBalance()));
        ok(pay("0.01"));
        assertEquals(InvoiceState.PAID, reload().getState());
    }

    @Test
    void invalidPaymentsAreRejectedAndChangeNothing() {
        assertTrue(pay("1000.01").isFailure(), "more than the balance");
        assertTrue(pay("0").isFailure(), "zero");
        assertTrue(pay("-5").isFailure(), "negative");
        assertTrue(pay("10.005").isFailure(), "fractions of a piastre");
        assertTrue(h.app.billing().recordPayment(invoice.getId(), money("10"), null, "").isFailure(), "no method");

        assertEquals(0, reload().getPayments().size());
        assertEquals(InvoiceState.UNPAID, reload().getState());
    }

    @Test
    void discountAndInsuranceAreAppliedAsDecoratorsInOrder() {
        ok(h.app.hospital().adjustInvoice(invoice.getId(), money("10"), money("50"), "AXA Egypt"));

        Invoice adjusted = reload();
        assertEquals(0, money("450.00").compareTo(adjusted.getTotal()), "1000 - 10% = 900, insurer pays half");
        List<InvoiceCharge.Adjustment> steps = adjusted.charge().adjustments();
        assertEquals(2, steps.size());
        assertEquals(0, money("-100.00").compareTo(steps.get(0).delta()));
        assertEquals(0, money("-450.00").compareTo(steps.get(1).delta()));
        assertTrue(steps.get(1).label().contains("AXA Egypt"));
    }

    @Test
    void adjustmentsCannotPushTheTotalBelowWhatWasPaidAndAreRolledBackTogether() {
        ok(pay("600.00"));

        Result<Invoice> result = h.app.hospital().adjustInvoice(invoice.getId(), money("10"), money("50"), "AXA Egypt");

        assertTrue(result.isFailure());
        Invoice unchanged = reload();
        assertEquals(0, unchanged.getDiscountPercent() == null ? 0 : unchanged.getDiscountPercent().signum(),
                "the discount applied in the same transaction was rolled back");
        assertEquals(0, money("1000.00").compareTo(unchanged.getTotal()));
    }

    @Test
    void outOfRangePercentagesAreRejected() {
        assertTrue(h.app.billing().applyDiscount(invoice.getId(), money("120")).isFailure());
        assertTrue(h.app.billing().applyInsurance(invoice.getId(), money("-1"), "AXA").isFailure());
        assertTrue(h.app.billing().applyInsurance(invoice.getId(), money("20"), " ").isFailure(), "provider required");
    }

    @Test
    void manualInvoicesNeedValidLines() {
        String patientId = invoice.getPatientId();

        assertTrue(h.app.billing().createManual(patientId, "Empty", List.of()).isFailure());
        assertTrue(h.app.billing().createManual(patientId, "Bad", List.of(
                new InvoiceLine(LineItemType.OTHER, "Thing", 0, money("10")))).isFailure());
        assertTrue(h.app.billing().createManual("P-9999", "Unknown", List.of(
                new InvoiceLine(LineItemType.OTHER, "Thing", 1, money("10")))).isFailure());
    }

    @Test
    void outstandingTotalsFollowPayments() {
        assertEquals(0, money("1000.00").compareTo(h.app.billing().outstandingTotal()));
        ok(pay("250.00"));
        assertEquals(0, money("750.00").compareTo(h.app.billing().outstandingTotal()));
        assertEquals(0, money("250.00").compareTo(h.app.billing().revenueBetween(TestHospital.TODAY, TestHospital.TODAY)));
    }
}
