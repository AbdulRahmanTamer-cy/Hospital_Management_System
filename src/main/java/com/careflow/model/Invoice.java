package com.careflow.model;

import com.careflow.common.Money;
import com.careflow.enums.InvoiceState;
import com.careflow.patterns.decorator.InvoiceCharge;
import com.careflow.patterns.decorator.InvoicePricing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * A bill for consultations, tests or medication, with the payments received against it.
 *
 * <p>The amount due is computed through the Decorator chain in {@link InvoicePricing}; the
 * {@link InvoiceState} is derived from that amount and the payments, so it can never disagree
 * with the actual numbers. Invoices are assembled with the <b>Builder pattern</b>.</p>
 */
public final class Invoice implements Identifiable {

    private String id;
    private String patientId;
    private String consultationId;
    private String title;
    private LocalDateTime createdAt;
    private List<InvoiceLine> lines = new ArrayList<>();
    private BigDecimal discountPercent = BigDecimal.ZERO;
    private BigDecimal insuranceCoveragePercent = BigDecimal.ZERO;
    private String insuranceProvider;
    private List<Payment> payments = new ArrayList<>();

    private Invoice() {
        // used by the JSON mapper and the builder
    }

    public static Builder builder(String id, String patientId) {
        return new Builder(id, patientId);
    }

    public InvoiceCharge charge() {
        return InvoicePricing.of(this);
    }

    public BigDecimal getSubtotal() {
        return Money.normalize(lines.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Amount the patient owes after discounts and insurance. */
    public BigDecimal getTotal() {
        return charge().amount();
    }

    public BigDecimal getAmountPaid() {
        return Money.normalize(getPayments().stream().map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    public BigDecimal getBalance() {
        return Money.normalize(getTotal().subtract(getAmountPaid()).max(BigDecimal.ZERO));
    }

    public InvoiceState getState() {
        if (getBalance().signum() == 0) {
            return InvoiceState.PAID;
        }
        return getAmountPaid().signum() > 0 ? InvoiceState.PARTIALLY_PAID : InvoiceState.UNPAID;
    }

    public void addPayment(Payment payment) {
        payments.add(payment);
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent;
    }

    public void setInsurance(BigDecimal coveragePercent, String provider) {
        this.insuranceCoveragePercent = coveragePercent;
        this.insuranceProvider = provider;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getConsultationId() {
        return consultationId;
    }

    public String getTitle() {
        return title;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<InvoiceLine> getLines() {
        return List.copyOf(lines);
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public BigDecimal getInsuranceCoveragePercent() {
        return insuranceCoveragePercent;
    }

    public String getInsuranceProvider() {
        return insuranceProvider;
    }

    /** Payments, oldest first. */
    public List<Payment> getPayments() {
        return payments.stream().sorted(Comparator.comparing(Payment::paidAt)).toList();
    }

    /** Step-by-step construction of an {@link Invoice}. */
    public static final class Builder {

        private final Invoice invoice = new Invoice();

        private Builder(String id, String patientId) {
            invoice.id = Objects.requireNonNull(id);
            invoice.patientId = Objects.requireNonNull(patientId);
        }

        public Builder title(String title) {
            invoice.title = title;
            return this;
        }

        public Builder consultation(String consultationId) {
            invoice.consultationId = consultationId;
            return this;
        }

        public Builder line(InvoiceLine line) {
            invoice.lines.add(line);
            return this;
        }

        public Builder lines(List<InvoiceLine> lines) {
            lines.forEach(this::line);
            return this;
        }

        public Builder discountPercent(BigDecimal percent) {
            invoice.discountPercent = percent;
            return this;
        }

        public Builder insurance(BigDecimal coveragePercent, String provider) {
            invoice.setInsurance(coveragePercent, provider);
            return this;
        }

        public Builder createdAt(LocalDateTime createdAt) {
            invoice.createdAt = createdAt;
            return this;
        }

        public Invoice build() {
            if (invoice.lines.isEmpty()) {
                throw new IllegalStateException("An invoice needs at least one line");
            }
            if (invoice.createdAt == null) {
                throw new IllegalStateException("An invoice needs a creation time");
            }
            return invoice;
        }
    }
}
