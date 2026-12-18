package com.careflow.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Audit entry written every time the pharmacy hands medication to a patient. */
public record DispenseRecord(
        String id,
        String prescriptionId,
        String patientId,
        String medicationId,
        String medicationName,
        int quantity,
        BigDecimal unitPrice,
        String dispensedBy,
        LocalDateTime dispensedAt) implements Identifiable {

    @Override
    public String getId() {
        return id;
    }

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
