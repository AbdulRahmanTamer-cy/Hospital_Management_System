package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.model.Patient;
import com.careflow.model.PatientDetails;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Registration, editing and lookup of patients. */
public final class PatientService {

    private final Repository<Patient> patients;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;
    private final Clock clock;

    public PatientService(Repository<Patient> patients, AccessGuard access, ActivityLog activity,
                          EventBus events, Clock clock) {
        this.patients = patients;
        this.access = access;
        this.activity = activity;
        this.events = events;
        this.clock = clock;
    }

    public Result<Patient> register(PatientDetails details) {
        access.require(Permission.MANAGE_PATIENTS);
        Validation v = PatientValidator.validate(details, LocalDate.now(clock));
        if (v.hasErrors()) {
            return v.toFailure();
        }
        Optional<String> duplicate = findDuplicate(details, null);
        if (duplicate.isPresent()) {
            return Result.fail(duplicate.get());
        }
        String id = IdGenerator.next("P-", 1001, patients.ids(), 4);
        Patient patient = new Patient(id, details, LocalDateTime.now(clock));
        patients.save(patient);
        activity.record(ActivityCategory.PATIENT, "Registered " + patient.getFullName() + " (" + id + ")");
        events.publish(EventTopic.PATIENTS, "Patient registered");
        return Result.ok(patient);
    }

    public Result<Patient> update(String patientId, PatientDetails details) {
        access.require(Permission.MANAGE_PATIENTS);
        Patient patient = patients.findById(patientId).orElse(null);
        if (patient == null) {
            return Result.fail("No patient with ID " + patientId + " exists.");
        }
        Validation v = PatientValidator.validate(details, LocalDate.now(clock));
        if (v.hasErrors()) {
            return v.toFailure();
        }
        Optional<String> duplicate = findDuplicate(details, patientId);
        if (duplicate.isPresent()) {
            return Result.fail(duplicate.get());
        }
        patient.apply(details);
        patients.save(patient);
        activity.record(ActivityCategory.PATIENT, "Updated details of " + patient.getFullName() + " (" + patientId + ")");
        events.publish(EventTopic.PATIENTS, "Patient updated");
        return Result.ok(patient);
    }

    public Optional<Patient> find(String patientId) {
        return patients.findById(patientId);
    }

    /** All patients, most recently registered first. */
    public List<Patient> all() {
        return patients.findAll().stream()
                .sorted(Comparator.comparing(Patient::getRegisteredAt).reversed())
                .toList();
    }

    /** Matches name, patient ID or phone number (ignoring spaces and dashes). */
    public List<Patient> search(String query) {
        if (Validation.isBlank(query)) {
            return all();
        }
        String text = query.trim().toLowerCase(Locale.ROOT);
        String digits = PatientValidator.digitsOf(query);
        return all().stream()
                .filter(p -> p.getFullName().toLowerCase(Locale.ROOT).contains(text)
                        || p.getId().toLowerCase(Locale.ROOT).contains(text)
                        || (digits.length() >= 3 && PatientValidator.digitsOf(p.getPhone()).contains(digits)))
                .toList();
    }

    public int count() {
        return patients.count();
    }

    private Optional<String> findDuplicate(PatientDetails details, String ignoreId) {
        String phone = PatientValidator.digitsOf(details.phone());
        for (Patient other : patients.findAll()) {
            if (other.getId().equals(ignoreId)) {
                continue;
            }
            if (PatientValidator.digitsOf(other.getPhone()).equals(phone)) {
                return Optional.of("The phone number is already registered to " + other.getFullName()
                        + " (" + other.getId() + ").");
            }
            if (other.getFullName().equalsIgnoreCase(details.fullName().trim())
                    && other.getDateOfBirth().equals(details.dateOfBirth())) {
                return Optional.of("A patient with the same name and date of birth already exists ("
                        + other.getId() + ").");
            }
        }
        return Optional.empty();
    }
}
