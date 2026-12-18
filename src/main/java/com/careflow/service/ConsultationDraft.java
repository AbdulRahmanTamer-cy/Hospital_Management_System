package com.careflow.service;

import com.careflow.model.VitalSigns;

import java.util.List;

/** Everything the doctor entered on the consultation screen before pressing "Complete". */
public record ConsultationDraft(
        String symptoms,
        VitalSigns vitals,
        String diagnosis,
        String notes,
        List<String> requestedTests,
        List<PrescriptionLine> prescription,
        String prescriptionNotes) {

    public ConsultationDraft {
        vitals = vitals == null ? VitalSigns.none() : vitals;
        requestedTests = requestedTests == null ? List.of() : List.copyOf(requestedTests);
        prescription = prescription == null ? List.of() : List.copyOf(prescription);
    }

    /** One medication the doctor wants to prescribe. */
    public record PrescriptionLine(String medicationId, String dosage, String frequency,
                                   int durationDays, int quantity, String instructions) {
    }
}
