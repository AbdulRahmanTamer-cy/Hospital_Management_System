package com.careflow.model;

import com.careflow.enums.PrescriptionStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Medication ordered by a doctor and later fulfilled (fully or partially) by the pharmacy.
 *
 * <p>Created with the <b>Builder pattern</b>: a prescription has a variable number of items and
 * several optional fields, and must contain at least one item to be valid.</p>
 */
public final class Prescription implements Identifiable {

    private String id;
    private String consultationId;
    private String patientId;
    private String doctorId;
    private LocalDateTime createdAt;
    private List<PrescriptionItem> items = new ArrayList<>();
    private PrescriptionStatus status = PrescriptionStatus.PENDING;
    private String notes;
    private String rejectionReason;

    private Prescription() {
        // used by the JSON mapper and the builder
    }

    public static Builder builder(String id, String patientId, String doctorId) {
        return new Builder(id, patientId, doctorId);
    }

    /** Records that {@code amount} units of item {@code index} were handed to the patient. */
    public void recordDispensed(int index, int amount) {
        items.get(index).recordDispensed(amount);
        boolean allDone = items.stream().allMatch(PrescriptionItem::isFullyDispensed);
        boolean anyDone = items.stream().anyMatch(i -> i.getDispensedQuantity() > 0);
        status = allDone ? PrescriptionStatus.DISPENSED
                : anyDone ? PrescriptionStatus.PARTIALLY_DISPENSED : PrescriptionStatus.PENDING;
    }

    public void reject(String reason) {
        status = PrescriptionStatus.REJECTED;
        rejectionReason = reason;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getConsultationId() {
        return consultationId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<PrescriptionItem> getItems() {
        return List.copyOf(items);
    }

    public PrescriptionStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    /** Step-by-step construction of a {@link Prescription}. */
    public static final class Builder {

        private final Prescription prescription = new Prescription();

        private Builder(String id, String patientId, String doctorId) {
            prescription.id = Objects.requireNonNull(id);
            prescription.patientId = Objects.requireNonNull(patientId);
            prescription.doctorId = Objects.requireNonNull(doctorId);
        }

        public Builder consultation(String consultationId) {
            prescription.consultationId = consultationId;
            return this;
        }

        public Builder item(PrescriptionItem item) {
            prescription.items.add(item);
            return this;
        }

        public Builder items(List<PrescriptionItem> items) {
            items.forEach(this::item);
            return this;
        }

        public Builder notes(String notes) {
            prescription.notes = notes;
            return this;
        }

        public Builder createdAt(LocalDateTime createdAt) {
            prescription.createdAt = createdAt;
            return this;
        }

        public Prescription build() {
            if (prescription.items.isEmpty()) {
                throw new IllegalStateException("A prescription needs at least one medication");
            }
            if (prescription.createdAt == null) {
                throw new IllegalStateException("A prescription needs a creation time");
            }
            return prescription;
        }
    }
}
