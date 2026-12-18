package com.careflow.model;

import com.careflow.enums.Gender;

import java.time.LocalDate;
import java.util.List;

/** The editable part of a patient record, as entered on the registration form. */
public record PatientDetails(
        String fullName,
        String phone,
        String email,
        String address,
        LocalDate dateOfBirth,
        Gender gender,
        String bloodType,
        List<String> allergies,
        String emergencyContactName,
        String emergencyContactPhone) {

    public PatientDetails {
        allergies = allergies == null ? List.of() : List.copyOf(allergies);
    }
}
