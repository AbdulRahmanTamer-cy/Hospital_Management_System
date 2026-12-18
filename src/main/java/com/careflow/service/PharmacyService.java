package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Money;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.enums.StockStatus;
import com.careflow.model.DispenseRecord;
import com.careflow.model.Medication;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.Repository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Prescription fulfilment and medication inventory. */
public final class PharmacyService {

    private final Repository<Medication> medications;
    private final Repository<Prescription> prescriptions;
    private final Repository<DispenseRecord> dispenseRecords;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;
    private final Clock clock;

    public PharmacyService(Repository<Medication> medications, Repository<Prescription> prescriptions,
                           Repository<DispenseRecord> dispenseRecords, AccessGuard access, ActivityLog activity,
                           EventBus events, Clock clock) {
        this.medications = medications;
        this.prescriptions = prescriptions;
        this.dispenseRecords = dispenseRecords;
        this.access = access;
        this.activity = activity;
        this.events = events;
        this.clock = clock;
    }

    /** Medication handed over in one dispensing action. */
    public record DispenseOutcome(Prescription prescription, List<DispenseRecord> records) {

        public BigDecimal total() {
            return Money.normalize(records.stream().map(DispenseRecord::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }

    /** Fields of the "Add / edit medication" form. */
    public record MedicationDetails(String name, String form, String strength, int reorderThreshold, BigDecimal unitPrice) {
    }

    // ---------------------------------------------------------------- dispensing

    /**
     * Dispenses the given quantity of each prescription item (by item index). Quantities may be
     * smaller than prescribed for partial fulfilment, but never more than what is left to dispense
     * or what is in stock.
     */
    public Result<DispenseOutcome> dispense(String prescriptionId, Map<Integer, Integer> quantities) {
        access.require(Permission.DISPENSE_MEDICATION);
        Prescription prescription = prescriptions.findById(prescriptionId).orElse(null);
        if (prescription == null) {
            return Result.fail("Prescription not found.");
        }
        if (!prescription.getStatus().isOpen()) {
            return Result.fail("Prescription " + prescriptionId + " is already " + prescription.getStatus().label().toLowerCase() + ".");
        }

        List<PrescriptionItem> items = prescription.getItems();
        Map<String, Medication> stock = new HashMap<>();
        Map<String, Integer> requestedPerMedication = new HashMap<>();
        Validation v = new Validation();
        int totalRequested = 0;
        for (Map.Entry<Integer, Integer> entry : quantities.entrySet()) {
            int index = entry.getKey();
            int quantity = entry.getValue() == null ? 0 : entry.getValue();
            if (index < 0 || index >= items.size()) {
                v.check(false, "Unknown prescription line.");
                continue;
            }
            if (quantity == 0) {
                continue;
            }
            PrescriptionItem item = items.get(index);
            Medication medication = stock.computeIfAbsent(item.getMedicationId(),
                    id -> medications.findById(id).orElse(null));
            v.check(quantity > 0, item.getMedicationName() + ": quantity cannot be negative.");
            v.check(quantity <= item.remainingQuantity(), item.getMedicationName() + ": only "
                    + item.remainingQuantity() + " left to dispense on this prescription.");
            if (medication == null) {
                v.check(false, item.getMedicationName() + " is no longer in the inventory.");
                continue;
            }
            int requested = requestedPerMedication.merge(medication.getId(), Math.max(quantity, 0), Integer::sum);
            v.check(medication.hasStock(requested), medication.getName() + ": only " + medication.getStockQuantity()
                    + " in stock" + (medication.getStockQuantity() == 0 ? " (out of stock)." : "."));
            totalRequested += Math.max(quantity, 0);
        }
        if (!v.hasErrors() && totalRequested == 0) {
            v.check(false, "Enter a quantity to dispense for at least one medication.");
        }
        if (v.hasErrors()) {
            return v.toFailure();
        }

        LocalDateTime now = LocalDateTime.now(clock);
        Map<String, StockStatus> statusBefore = new HashMap<>();
        List<DispenseRecord> records = new ArrayList<>();
        List<String> existingRecordIds = new ArrayList<>(dispenseRecords.ids());
        for (Map.Entry<Integer, Integer> entry : quantities.entrySet()) {
            int quantity = entry.getValue() == null ? 0 : entry.getValue();
            if (quantity <= 0) {
                continue;
            }
            PrescriptionItem item = items.get(entry.getKey());
            Medication medication = stock.get(item.getMedicationId());
            statusBefore.putIfAbsent(medication.getId(), medication.getStockStatus());
            medication.removeStock(quantity);
            prescription.recordDispensed(entry.getKey(), quantity);
            String recordId = IdGenerator.next("DSP-", 1, existingRecordIds, 5);
            existingRecordIds.add(recordId);
            records.add(new DispenseRecord(recordId, prescriptionId, prescription.getPatientId(), medication.getId(),
                    medication.getDisplayName(), quantity, medication.getUnitPrice(), access.actorName(), now));
        }

        stock.values().stream().filter(m -> statusBefore.containsKey(m.getId())).forEach(medications::save);
        prescriptions.save(prescription);
        records.forEach(dispenseRecords::save);

        activity.record(ActivityCategory.PHARMACY, "Dispensed " + records.size() + " item(s) for " + prescriptionId
                + " - " + prescription.getStatus().label().toLowerCase());
        events.publish(EventTopic.PHARMACY, "Medication dispensed");
        for (Medication medication : stock.values()) {
            StockStatus before = statusBefore.get(medication.getId());
            if (before != null && before != medication.getStockStatus() && medication.getStockStatus() != StockStatus.IN_STOCK) {
                announceStockLevel(medication);
            }
        }
        return Result.ok(new DispenseOutcome(prescription, records));
    }

    public Result<Prescription> reject(String prescriptionId, String reason) {
        access.require(Permission.DISPENSE_MEDICATION);
        Prescription prescription = prescriptions.findById(prescriptionId).orElse(null);
        if (prescription == null) {
            return Result.fail("Prescription not found.");
        }
        if (!prescription.getStatus().isOpen()) {
            return Result.fail("Only pending prescriptions can be rejected.");
        }
        if (Validation.isBlank(reason)) {
            return Result.fail("Give a reason for rejecting the prescription.");
        }
        prescription.reject(reason.trim());
        prescriptions.save(prescription);
        activity.record(ActivityCategory.PHARMACY, "Rejected prescription " + prescriptionId + " - " + reason.trim());
        events.publish(EventTopic.PHARMACY, "Prescription rejected");
        return Result.ok(prescription);
    }

    // ---------------------------------------------------------------- inventory

    public Result<Medication> addMedication(MedicationDetails details, int initialStock) {
        access.require(Permission.MANAGE_INVENTORY);
        Validation v = validate(details, null);
        v.check(initialStock >= 0, "Initial stock cannot be negative.");
        if (v.hasErrors()) {
            return v.toFailure();
        }
        String id = IdGenerator.next("MED-", 1, medications.ids(), 3);
        Medication medication = new Medication(id, details.name().trim(), details.form().trim(), details.strength().trim(),
                initialStock, details.reorderThreshold(), Money.normalize(details.unitPrice()));
        medications.save(medication);
        activity.record(ActivityCategory.PHARMACY, "Added " + medication.getDisplayName() + " to the inventory");
        events.publish(EventTopic.PHARMACY, "Medication added");
        return Result.ok(medication);
    }

    public Result<Medication> updateMedication(String medicationId, MedicationDetails details) {
        access.require(Permission.MANAGE_INVENTORY);
        Medication medication = medications.findById(medicationId).orElse(null);
        if (medication == null) {
            return Result.fail("Medication not found.");
        }
        Validation v = validate(details, medicationId);
        if (v.hasErrors()) {
            return v.toFailure();
        }
        medication.setName(details.name().trim());
        medication.setForm(details.form().trim());
        medication.setStrength(details.strength().trim());
        medication.setReorderThreshold(details.reorderThreshold());
        medication.setUnitPrice(Money.normalize(details.unitPrice()));
        medications.save(medication);
        events.publish(EventTopic.PHARMACY, "Medication updated");
        return Result.ok(medication);
    }

    public Result<Medication> restock(String medicationId, int quantity) {
        access.require(Permission.MANAGE_INVENTORY);
        Medication medication = medications.findById(medicationId).orElse(null);
        if (medication == null) {
            return Result.fail("Medication not found.");
        }
        if (quantity <= 0 || quantity > 100_000) {
            return Result.fail("Restock quantity must be between 1 and 100,000.");
        }
        medication.addStock(quantity);
        medications.save(medication);
        activity.record(ActivityCategory.PHARMACY, "Restocked " + medication.getName() + " (+" + quantity + ")");
        events.publish(EventTopic.PHARMACY, "Stock updated");
        events.publish(EventTopic.STOCK_ALERT, medication.getName() + " restocked");
        return Result.ok(medication);
    }

    public List<Medication> inventory() {
        return medications.findAll().stream().sorted(Comparator.comparing(Medication::getName)).toList();
    }

    /** Medication at or below its reorder threshold, most urgent first. */
    public List<Medication> lowStock() {
        return inventory().stream()
                .filter(m -> m.getStockStatus() != StockStatus.IN_STOCK)
                .sorted(Comparator.comparing(Medication::getStockQuantity))
                .toList();
    }

    public Optional<Medication> medication(String id) {
        return medications.findById(id);
    }

    /** Open prescriptions, oldest first. */
    public List<Prescription> pending() {
        return prescriptions.findWhere(p -> p.getStatus().isOpen()).stream()
                .sorted(Comparator.comparing(Prescription::getCreatedAt))
                .toList();
    }

    public List<Prescription> allPrescriptions() {
        return prescriptions.findAll().stream()
                .sorted(Comparator.comparing(Prescription::getCreatedAt).reversed())
                .toList();
    }

    public List<DispenseRecord> dispenseHistory() {
        return dispenseRecords.findAll().stream()
                .sorted(Comparator.comparing(DispenseRecord::dispensedAt).reversed())
                .toList();
    }

    private void announceStockLevel(Medication medication) {
        String message = medication.getStockStatus() == StockStatus.OUT_OF_STOCK
                ? medication.getName() + " is now out of stock"
                : medication.getName() + " is running low (" + medication.getStockQuantity() + " left)";
        activity.record(ActivityCategory.PHARMACY, message);
        events.publish(EventTopic.STOCK_ALERT, message);
    }

    private Validation validate(MedicationDetails details, String ignoreId) {
        Validation v = new Validation()
                .check(!Validation.isBlank(details.name()), "Medication name is required.")
                .check(!Validation.isBlank(details.form()), "Form is required (tablet, syrup...).")
                .check(!Validation.isBlank(details.strength()), "Strength is required (e.g. 500 mg).")
                .check(details.reorderThreshold() >= 0, "Reorder threshold cannot be negative.")
                .check(details.unitPrice() != null && details.unitPrice().signum() > 0, "Unit price must be greater than zero.");
        if (!Validation.isBlank(details.name()) && !Validation.isBlank(details.strength())) {
            boolean exists = medications.findAll().stream().anyMatch(m -> !m.getId().equals(ignoreId)
                    && m.getName().equalsIgnoreCase(details.name().trim())
                    && m.getStrength().equalsIgnoreCase(details.strength().trim())
                    && m.getForm().equalsIgnoreCase(details.form() == null ? "" : details.form().trim()));
            v.check(!exists, details.name().trim() + " " + details.strength().trim() + " is already in the inventory.");
        }
        return v;
    }
}
