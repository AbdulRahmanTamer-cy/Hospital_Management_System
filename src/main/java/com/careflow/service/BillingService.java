package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Money;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.PaymentMethod;
import com.careflow.enums.Permission;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Patient;
import com.careflow.model.Payment;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.ReadOnlyRepository;
import com.careflow.repository.Repository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Invoices, discounts, insurance and payments. */
public final class BillingService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final Repository<Invoice> invoices;
    private final ReadOnlyRepository<Patient> patients;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;
    private final Clock clock;

    public BillingService(Repository<Invoice> invoices, ReadOnlyRepository<Patient> patients, AccessGuard access,
                          ActivityLog activity, EventBus events, Clock clock) {
        this.invoices = invoices;
        this.patients = patients;
        this.access = access;
        this.activity = activity;
        this.events = events;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- invoices

    /**
     * Issues an invoice. Called by the facade as part of a workflow the current user is already
     * allowed to perform (completing a consultation, dispensing medication), so it does not check
     * billing permissions itself.
     */
    public Result<Invoice> issue(String patientId, String title, String consultationId, List<InvoiceLine> lines) {
        if (!patients.existsById(patientId)) {
            return Result.fail("No patient with ID " + patientId + " exists.");
        }
        List<InvoiceLine> billable = lines.stream().filter(l -> l.quantity() > 0).toList();
        if (billable.isEmpty()) {
            return Result.fail("An invoice needs at least one item.");
        }
        for (InvoiceLine line : billable) {
            if (line.unitPrice() == null || line.unitPrice().signum() < 0) {
                return Result.fail("Prices cannot be negative.");
            }
        }
        Invoice invoice = Invoice.builder(IdGenerator.next("INV-", 2001, invoices.ids(), 4), patientId)
                .title(title)
                .consultation(consultationId)
                .lines(billable)
                .createdAt(LocalDateTime.now(clock))
                .build();
        invoices.save(invoice);
        events.publish(EventTopic.BILLING, "Invoice " + invoice.getId() + " issued");
        return Result.ok(invoice);
    }

    /** An invoice created by hand from the billing screen. */
    public Result<Invoice> createManual(String patientId, String title, List<InvoiceLine> lines) {
        access.require(Permission.MANAGE_BILLING);
        if (Validation.isBlank(title)) {
            return Result.fail("Give the invoice a title.");
        }
        Result<Invoice> result = issue(patientId, title.trim(), null, lines);
        if (result.isOk()) {
            Invoice invoice = result.value();
            activity.record(ActivityCategory.BILLING, "Created invoice " + invoice.getId() + " - " + Money.format(invoice.getTotal()));
        }
        return result;
    }

    public Result<Invoice> applyDiscount(String invoiceId, BigDecimal percent) {
        access.require(Permission.MANAGE_BILLING);
        Invoice invoice = invoices.findById(invoiceId).orElse(null);
        if (invoice == null) {
            return Result.fail("Invoice not found.");
        }
        if (percent == null || percent.signum() < 0 || percent.compareTo(HUNDRED) > 0) {
            return Result.fail("Discount must be between 0% and 100%.");
        }
        invoice.setDiscountPercent(percent);
        return saveAdjusted(invoice, "Applied " + percent.stripTrailingZeros().toPlainString() + "% discount to " + invoiceId);
    }

    public Result<Invoice> applyInsurance(String invoiceId, BigDecimal coveragePercent, String provider) {
        access.require(Permission.MANAGE_BILLING);
        Invoice invoice = invoices.findById(invoiceId).orElse(null);
        if (invoice == null) {
            return Result.fail("Invoice not found.");
        }
        if (coveragePercent == null || coveragePercent.signum() < 0 || coveragePercent.compareTo(HUNDRED) > 0) {
            return Result.fail("Insurance coverage must be between 0% and 100%.");
        }
        if (coveragePercent.signum() > 0 && Validation.isBlank(provider)) {
            return Result.fail("Enter the insurance provider.");
        }
        invoice.setInsurance(coveragePercent, provider == null ? null : provider.trim());
        return saveAdjusted(invoice, "Applied " + coveragePercent.stripTrailingZeros().toPlainString()
                + "% insurance coverage to " + invoiceId);
    }

    private Result<Invoice> saveAdjusted(Invoice invoice, String message) {
        if (invoice.getTotal().compareTo(invoice.getAmountPaid()) < 0) {
            return Result.fail("The new total would be less than the " + Money.format(invoice.getAmountPaid())
                    + " already paid.");
        }
        invoices.save(invoice);
        activity.record(ActivityCategory.BILLING, message);
        events.publish(EventTopic.BILLING, "Invoice updated");
        return Result.ok(invoice);
    }

    // ---------------------------------------------------------------- payments

    public Result<Invoice> recordPayment(String invoiceId, BigDecimal amount, PaymentMethod method, String reference) {
        access.require(Permission.MANAGE_BILLING);
        Invoice invoice = invoices.findById(invoiceId).orElse(null);
        if (invoice == null) {
            return Result.fail("Invoice not found.");
        }
        if (invoice.getState() == InvoiceState.PAID) {
            return Result.fail("Invoice " + invoiceId + " is already fully paid.");
        }
        if (amount == null || amount.signum() <= 0) {
            return Result.fail("Payment amount must be greater than zero.");
        }
        if (amount.scale() > 2 && amount.stripTrailingZeros().scale() > 2) {
            return Result.fail("Payment amount cannot have more than two decimals.");
        }
        BigDecimal payment = Money.normalize(amount);
        if (payment.compareTo(invoice.getBalance()) > 0) {
            return Result.fail("Payment of " + Money.format(payment) + " exceeds the remaining balance of "
                    + Money.format(invoice.getBalance()) + ".");
        }
        if (method == null) {
            return Result.fail("Choose a payment method.");
        }
        String paymentId = IdGenerator.next("PAY-", 1, allPaymentIds(), 5);
        invoice.addPayment(new Payment(paymentId, payment, method, LocalDateTime.now(clock), access.actorName(),
                reference == null ? "" : reference.trim()));
        invoices.save(invoice);
        activity.record(ActivityCategory.BILLING, "Received " + Money.format(payment) + " (" + method.label().toLowerCase()
                + ") for " + invoiceId + " - " + invoice.getState().label().toLowerCase());
        events.publish(EventTopic.BILLING, "Payment recorded");
        return Result.ok(invoice);
    }

    private List<String> allPaymentIds() {
        List<String> ids = new ArrayList<>();
        invoices.findAll().forEach(i -> i.getPayments().forEach(p -> ids.add(p.id())));
        return ids;
    }

    // ---------------------------------------------------------------- queries

    public List<Invoice> all() {
        return invoices.findAll().stream().sorted(Comparator.comparing(Invoice::getCreatedAt).reversed()).toList();
    }

    public List<Invoice> forPatient(String patientId) {
        return all().stream().filter(i -> i.getPatientId().equals(patientId)).toList();
    }

    public List<Invoice> outstanding() {
        return all().stream().filter(i -> i.getState() != InvoiceState.PAID).toList();
    }

    public Optional<Invoice> find(String invoiceId) {
        return invoices.findById(invoiceId);
    }

    public BigDecimal outstandingTotal() {
        return Money.normalize(outstanding().stream().map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Money actually received between the two dates (inclusive). */
    public BigDecimal revenueBetween(LocalDate from, LocalDate to) {
        return Money.normalize(invoices.findAll().stream()
                .flatMap(i -> i.getPayments().stream())
                .filter(p -> !p.paidAt().toLocalDate().isBefore(from) && !p.paidAt().toLocalDate().isAfter(to))
                .map(Payment::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
