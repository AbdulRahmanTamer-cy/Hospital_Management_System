package com.careflow.model;

/** One medication line of a prescription and how much of it has been dispensed so far. */
public class PrescriptionItem {

    private String medicationId;
    private String medicationName;
    private String dosage;
    private String frequency;
    private int durationDays;
    private int quantity;
    private String instructions;
    private int dispensedQuantity;

    private PrescriptionItem() {
        // used by the JSON mapper
    }

    public PrescriptionItem(String medicationId, String medicationName, String dosage, String frequency,
                            int durationDays, int quantity, String instructions) {
        this.medicationId = medicationId;
        this.medicationName = medicationName;
        this.dosage = dosage;
        this.frequency = frequency;
        this.durationDays = durationDays;
        this.quantity = quantity;
        this.instructions = instructions;
    }

    public int remainingQuantity() {
        return Math.max(0, quantity - dispensedQuantity);
    }

    public boolean isFullyDispensed() {
        return dispensedQuantity >= quantity;
    }

    void recordDispensed(int amount) {
        dispensedQuantity += amount;
    }

    public String getMedicationId() {
        return medicationId;
    }

    public String getMedicationName() {
        return medicationName;
    }

    public String getDosage() {
        return dosage;
    }

    public String getFrequency() {
        return frequency;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getInstructions() {
        return instructions;
    }

    public int getDispensedQuantity() {
        return dispensedQuantity;
    }
}
