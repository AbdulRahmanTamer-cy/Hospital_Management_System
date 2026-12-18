package com.careflow.enums;

/** Patient gender as recorded at registration. */
public enum Gender {
    FEMALE("Female"),
    MALE("Male");

    private final String label;

    Gender(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
