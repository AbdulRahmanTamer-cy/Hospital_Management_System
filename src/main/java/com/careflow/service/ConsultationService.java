package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.Permission;
import com.careflow.model.Consultation;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.model.VitalSigns;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.ReadOnlyRepository;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Records consultations and the prescriptions written during them. */
public final class ConsultationService {

    private static final Pattern BLOOD_PRESSURE = Pattern.compile("^(\\d{2,3})\\s*/\\s*(\\d{2,3})$");

    private final Repository<Consultation> consultations;
    private final Repository<Prescription> prescriptions;
    private final ReadOnlyRepository<Patient> patients;
    private final ReadOnlyRepository<Medication> medications;
    private final AccessGuard access;
    private final EventBus events;
    private final Clock clock;

    public ConsultationService(Repository<Consultation> consultations, Repository<Prescription> prescriptions,
                               ReadOnlyRepository<Patient> patients, ReadOnlyRepository<Medication> medications,
                               AccessGuard access, EventBus events, Clock clock) {
        this.consultations = consultations;
        this.prescriptions = prescriptions;
        this.patients = patients;
        this.medications = medications;
        this.access = access;
        this.events = events;
        this.clock = clock;
    }

    /** The saved consultation and, if medication was ordered, its prescription. */
    public record Outcome(Consultation consultation, Prescription prescription) {

        public Optional<Prescription> optionalPrescription() {
            return Optional.ofNullable(prescription);
        }
    }

    public Result<Outcome> record(String appointmentId, String patientId, String doctorId, ConsultationDraft draft) {
        access.require(Permission.CONDUCT_CONSULTATION);
        Patient patient = patients.findById(patientId).orElse(null);
        if (patient == null) {
            return Result.fail("Patient not found.");
        }
        Validation v = validate(draft, patient);
        if (v.hasErrors()) {
            return v.toFailure();
        }

        LocalDateTime now = LocalDateTime.now(clock);
        String consultationId = IdGenerator.next("C-", 5001, consultations.ids(), 4);
        Prescription prescription = null;
        if (!draft.prescription().isEmpty()) {
            Prescription.Builder builder = Prescription.builder(IdGenerator.next("RX-", 3001, prescriptions.ids(), 4),
                            patientId, doctorId)
                    .consultation(consultationId)
                    .notes(draft.prescriptionNotes())
                    .createdAt(now);
            for (ConsultationDraft.PrescriptionLine line : draft.prescription()) {
                Medication medication = medications.findById(line.medicationId()).orElseThrow();
                builder.item(new PrescriptionItem(medication.getId(), medication.getDisplayName(), line.dosage().trim(),
                        line.frequency().trim(), line.durationDays(), line.quantity(),
                        line.instructions() == null ? "" : line.instructions().trim()));
            }
            prescription = builder.build();
        }

        Consultation consultation = Consultation.builder(consultationId, appointmentId, patientId, doctorId)
                .symptoms(trim(draft.symptoms()))
                .vitals(draft.vitals())
                .diagnosis(draft.diagnosis().trim())
                .notes(trim(draft.notes()))
                .requestTests(draft.requestedTests())
                .prescription(prescription == null ? null : prescription.getId())
                .completedAt(now)
                .build();

        if (prescription != null) {
            prescriptions.save(prescription);
            events.publish(EventTopic.PHARMACY, "New prescription " + prescription.getId());
        }
        consultations.save(consultation);
        events.publish(EventTopic.CLINICAL, "Consultation recorded");
        return Result.ok(new Outcome(consultation, prescription));
    }

    /** A patient's consultations, newest first. */
    public List<Consultation> historyFor(String patientId) {
        return consultations.findWhere(c -> c.getPatientId().equals(patientId)).stream()
                .sorted(Comparator.comparing(Consultation::getCompletedAt).reversed())
                .toList();
    }

    public List<Consultation> all() {
        return consultations.findAll();
    }

    public Optional<Consultation> forAppointment(String appointmentId) {
        return consultations.findWhere(c -> appointmentId.equals(c.getAppointmentId())).stream().findFirst();
    }

    public Optional<Prescription> prescription(String prescriptionId) {
        return prescriptionId == null ? Optional.empty() : prescriptions.findById(prescriptionId);
    }

    public List<Prescription> prescriptionsFor(String patientId) {
        return prescriptions.findWhere(p -> p.getPatientId().equals(patientId)).stream()
                .sorted(Comparator.comparing(Prescription::getCreatedAt).reversed())
                .toList();
    }

    private Validation validate(ConsultationDraft draft, Patient patient) {
        Validation v = new Validation();
        v.check(!Validation.isBlank(draft.diagnosis()), "Enter a diagnosis before completing the consultation.");
        validateVitals(draft.vitals(), v);
        for (String test : draft.requestedTests()) {
            v.check(MedicalTest.byName(test).isPresent(), "Unknown test: " + test);
        }
        for (ConsultationDraft.PrescriptionLine line : draft.prescription()) {
            Medication medication = line.medicationId() == null ? null : medications.findById(line.medicationId()).orElse(null);
            if (medication == null) {
                v.check(false, "Choose a medication for every prescription line.");
                continue;
            }
            String name = medication.getName();
            v.check(!Validation.isBlank(line.dosage()), name + ": dosage is required.");
            v.check(!Validation.isBlank(line.frequency()), name + ": frequency is required.");
            v.check(line.durationDays() >= 1 && line.durationDays() <= 365, name + ": duration must be 1-365 days.");
            v.check(line.quantity() >= 1 && line.quantity() <= 1000, name + ": quantity must be 1-1000.");
            for (String allergy : patient.getAllergies()) {
                boolean clash = name.toLowerCase(Locale.ROOT).contains(allergy.toLowerCase(Locale.ROOT))
                        || allergy.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
                v.check(!clash, patient.getFullName() + " is allergic to " + allergy + ". Do not prescribe " + name + ".");
            }
        }
        return v;
    }

    private static void validateVitals(VitalSigns vitals, Validation v) {
        if (!Validation.isBlank(vitals.bloodPressure())) {
            Matcher m = BLOOD_PRESSURE.matcher(vitals.bloodPressure().trim());
            boolean valid = m.matches();
            if (valid) {
                int systolic = Integer.parseInt(m.group(1));
                int diastolic = Integer.parseInt(m.group(2));
                valid = systolic >= 50 && systolic <= 260 && diastolic >= 30 && diastolic <= 160 && systolic > diastolic;
            }
            v.check(valid, "Blood pressure must look like 120/80 with realistic values.");
        }
        if (vitals.heartRate() != null) {
            v.check(vitals.heartRate() >= 20 && vitals.heartRate() <= 250, "Heart rate must be between 20 and 250 bpm.");
        }
        if (vitals.temperature() != null) {
            v.check(vitals.temperature() >= 30 && vitals.temperature() <= 45, "Temperature must be between 30 and 45 \u00B0C.");
        }
        if (vitals.oxygenSaturation() != null) {
            v.check(vitals.oxygenSaturation() >= 50 && vitals.oxygenSaturation() <= 100, "Oxygen saturation must be between 50 and 100%.");
        }
    }

    private static String trim(String text) {
        return text == null ? "" : text.trim();
    }
}
