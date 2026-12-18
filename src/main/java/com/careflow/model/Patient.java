package com.careflow.model;

import com.careflow.enums.Gender;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;

/** A registered patient and their demographic and safety information. */
public class Patient implements Identifiable {

    private String id;
    private String fullName;
    private String phone;
    private String email;
    private String address;
    private LocalDate dateOfBirth;
    private Gender gender;
    private String bloodType;
    private List<String> allergies = new ArrayList<>();
    private String emergencyContactName;
    private String emergencyContactPhone;
    private LocalDateTime registeredAt;

    private Patient() {
        // used by the JSON mapper
    }

    public Patient(String id, PatientDetails details, LocalDateTime registeredAt) {
        this.id = id;
        this.registeredAt = registeredAt;
        apply(details);
    }

    /** Replaces the editable fields with {@code details}. */
    public final void apply(PatientDetails details) {
        this.fullName = details.fullName().trim();
        this.phone = details.phone().trim();
        this.email = details.email() == null ? "" : details.email().trim();
        this.address = details.address() == null ? "" : details.address().trim();
        this.dateOfBirth = details.dateOfBirth();
        this.gender = details.gender();
        this.bloodType = details.bloodType();
        this.allergies = new ArrayList<>(details.allergies());
        this.emergencyContactName = details.emergencyContactName() == null ? "" : details.emergencyContactName().trim();
        this.emergencyContactPhone = details.emergencyContactPhone() == null ? "" : details.emergencyContactPhone().trim();
    }

    public PatientDetails toDetails() {
        return new PatientDetails(fullName, phone, email, address, dateOfBirth, gender, bloodType,
                List.copyOf(getAllergies()), emergencyContactName, emergencyContactPhone);
    }

    @Override
    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getAddress() {
        return address;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public Gender getGender() {
        return gender;
    }

    public String getBloodType() {
        return bloodType;
    }

    public List<String> getAllergies() {
        return allergies == null ? List.of() : List.copyOf(allergies);
    }

    public boolean hasAllergies() {
        return allergies != null && !allergies.isEmpty();
    }

    public String getEmergencyContactName() {
        return emergencyContactName;
    }

    public String getEmergencyContactPhone() {
        return emergencyContactPhone;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public int getAge(LocalDate today) {
        return dateOfBirth == null ? 0 : Period.between(dateOfBirth, today).getYears();
    }

    public String getInitials() {
        return Names.initials(fullName);
    }
}
