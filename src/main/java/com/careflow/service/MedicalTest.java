package com.careflow.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** A diagnostic test a doctor can request, with its price. */
public record MedicalTest(String name, BigDecimal price) {

    /** Tests offered by the hospital laboratory and imaging department. */
    public static final List<MedicalTest> CATALOG = List.of(
            new MedicalTest("Complete blood count (CBC)", new BigDecimal("250.00")),
            new MedicalTest("Lipid profile", new BigDecimal("400.00")),
            new MedicalTest("Blood glucose (fasting)", new BigDecimal("120.00")),
            new MedicalTest("HbA1c", new BigDecimal("350.00")),
            new MedicalTest("Liver function tests", new BigDecimal("450.00")),
            new MedicalTest("Kidney function tests", new BigDecimal("420.00")),
            new MedicalTest("Urinalysis", new BigDecimal("150.00")),
            new MedicalTest("Electrocardiogram (ECG)", new BigDecimal("300.00")),
            new MedicalTest("Chest X-ray", new BigDecimal("600.00")),
            new MedicalTest("Ultrasound", new BigDecimal("900.00")),
            new MedicalTest("MRI scan", new BigDecimal("3500.00")));

    public static Optional<MedicalTest> byName(String name) {
        return CATALOG.stream().filter(t -> t.name().equals(name)).findFirst();
    }
}
