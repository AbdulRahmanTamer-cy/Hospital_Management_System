package com.careflow.model;

/**
 * Vital signs captured during a consultation. Every value is optional because not all of them
 * are measured at every visit.
 *
 * @param bloodPressure    systolic/diastolic in mmHg, e.g. {@code "120/80"}
 * @param heartRate        beats per minute
 * @param temperature      degrees Celsius
 * @param oxygenSaturation SpO2 in percent
 */
public record VitalSigns(String bloodPressure, Integer heartRate, Double temperature, Integer oxygenSaturation) {

    public static VitalSigns none() {
        return new VitalSigns(null, null, null, null);
    }

    public boolean isEmpty() {
        return (bloodPressure == null || bloodPressure.isBlank())
                && heartRate == null && temperature == null && oxygenSaturation == null;
    }
}
