package com.careflow.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The clinical record of one completed visit: symptoms, vitals, diagnosis, notes, requested tests
 * and an optional prescription.
 *
 * <p>Built with the <b>Builder pattern</b> because most fields are optional and a consultation
 * should be immutable once recorded.</p>
 */
public final class Consultation implements Identifiable {

    private String id;
    private String appointmentId;
    private String patientId;
    private String doctorId;
    private LocalDateTime completedAt;
    private String symptoms;
    private VitalSigns vitals;
    private String diagnosis;
    private String notes;
    private List<String> requestedTests = new ArrayList<>();
    private String prescriptionId;

    private Consultation() {
        // used by the JSON mapper and the builder
    }

    public static Builder builder(String id, String appointmentId, String patientId, String doctorId) {
        return new Builder(id, appointmentId, patientId, doctorId);
    }

    @Override
    public String getId() {
        return id;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public VitalSigns getVitals() {
        return vitals == null ? VitalSigns.none() : vitals;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public String getNotes() {
        return notes;
    }

    public List<String> getRequestedTests() {
        return requestedTests == null ? List.of() : List.copyOf(requestedTests);
    }

    public String getPrescriptionId() {
        return prescriptionId;
    }

    /** Step-by-step construction of a {@link Consultation}. */
    public static final class Builder {

        private final Consultation consultation = new Consultation();

        private Builder(String id, String appointmentId, String patientId, String doctorId) {
            consultation.id = Objects.requireNonNull(id);
            consultation.appointmentId = appointmentId;
            consultation.patientId = Objects.requireNonNull(patientId);
            consultation.doctorId = Objects.requireNonNull(doctorId);
        }

        public Builder symptoms(String symptoms) {
            consultation.symptoms = symptoms;
            return this;
        }

        public Builder vitals(VitalSigns vitals) {
            consultation.vitals = vitals;
            return this;
        }

        public Builder diagnosis(String diagnosis) {
            consultation.diagnosis = diagnosis;
            return this;
        }

        public Builder notes(String notes) {
            consultation.notes = notes;
            return this;
        }

        public Builder requestTest(String testName) {
            consultation.requestedTests.add(testName);
            return this;
        }

        public Builder requestTests(List<String> testNames) {
            testNames.forEach(this::requestTest);
            return this;
        }

        public Builder prescription(String prescriptionId) {
            consultation.prescriptionId = prescriptionId;
            return this;
        }

        public Builder completedAt(LocalDateTime completedAt) {
            consultation.completedAt = completedAt;
            return this;
        }

        public Consultation build() {
            if (consultation.diagnosis == null || consultation.diagnosis.isBlank()) {
                throw new IllegalStateException("A consultation needs a diagnosis");
            }
            if (consultation.completedAt == null) {
                throw new IllegalStateException("A consultation needs a completion time");
            }
            return consultation;
        }
    }
}
