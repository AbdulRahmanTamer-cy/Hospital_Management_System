package com.careflow.repository;

import com.careflow.exception.StorageException;
import com.careflow.model.ActivityEntry;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Department;
import com.careflow.model.DispenseRecord;
import com.careflow.model.Doctor;
import com.careflow.model.Identifiable;
import com.careflow.model.Invoice;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.QueueToken;
import com.careflow.model.SystemSettings;
import com.careflow.model.User;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * All repositories of the application in one place, either backed by JSON files in a folder or
 * held purely in memory (tests, or when the data folder cannot be used).
 */
public final class DataStore {

    private final JsonCodec codec = new JsonCodec();
    private final Path folder;
    private final List<String> warnings = new ArrayList<>();
    private final List<InMemoryRepository<?>> all = new ArrayList<>();

    public final Repository<User> users;
    public final Repository<Patient> patients;
    public final Repository<Department> departments;
    public final Repository<Doctor> doctors;
    public final Repository<Appointment> appointments;
    public final Repository<QueueToken> queueTokens;
    public final Repository<Consultation> consultations;
    public final Repository<Prescription> prescriptions;
    public final Repository<Medication> medications;
    public final Repository<DispenseRecord> dispenseRecords;
    public final Repository<Invoice> invoices;
    public final Repository<ActivityEntry> activity;
    public final Repository<SystemSettings> settings;

    private DataStore(Path folder) {
        this.folder = folder;
        users = open("users", User.class);
        patients = open("patients", Patient.class);
        departments = open("departments", Department.class);
        doctors = open("doctors", Doctor.class);
        appointments = open("appointments", Appointment.class);
        queueTokens = open("queue", QueueToken.class);
        consultations = open("consultations", Consultation.class);
        prescriptions = open("prescriptions", Prescription.class);
        medications = open("medications", Medication.class);
        dispenseRecords = open("dispensing", DispenseRecord.class);
        invoices = open("invoices", Invoice.class);
        activity = open("activity", ActivityEntry.class);
        settings = open("settings", SystemSettings.class);
    }

    /** A store that lives only in memory. Nothing is written to disk. */
    public static DataStore inMemory() {
        return new DataStore(null);
    }

    /**
     * Opens the JSON files in {@code folder}. If the folder cannot be created or read, falls back
     * to an in-memory store and records a warning, so the application still starts.
     */
    public static DataStore openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            return new DataStore(folder);
        } catch (Exception e) {
            DataStore fallback = inMemory();
            fallback.warnings.add("The data folder " + folder + " is not accessible (" + e.getMessage()
                    + "). CareFlow is running in temporary mode and changes will not be saved.");
            return fallback;
        }
    }

    private <T extends Identifiable> Repository<T> open(String name, Class<T> type) {
        InMemoryRepository<T> repository;
        if (folder == null) {
            repository = new InMemoryRepository<>(type, codec);
        } else {
            try {
                JsonFileRepository<T> fileRepository = new JsonFileRepository<>(folder.resolve(name + ".json"), type, codec);
                fileRepository.loadWarning().ifPresent(warnings::add);
                repository = fileRepository;
            } catch (StorageException e) {
                throw new StorageException("Cannot open " + name + " data", e);
            }
        }
        all.add(repository);
        return repository;
    }

    /** Transaction manager covering every repository of this store. */
    public TransactionManager transactions() {
        return new SnapshotTransactionManager(all);
    }

    /** Problems found while opening the data, to be shown to the user. */
    public List<String> warnings() {
        return List.copyOf(warnings);
    }

    public boolean isPersistent() {
        return folder != null;
    }

    public Path folder() {
        return folder;
    }

    /** True when nothing has been stored yet, i.e. on first launch. */
    public boolean isEmpty() {
        return users.count() == 0;
    }
}
