package com.careflow.enums;

/** The five hospital roles that can sign in to CareFlow. */
public enum Role {
    ADMINISTRATOR("Administrator"),
    RECEPTIONIST("Receptionist"),
    DOCTOR("Doctor"),
    PHARMACIST("Pharmacist"),
    ACCOUNTANT("Accountant");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
