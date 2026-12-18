package com.careflow.service;

import com.careflow.common.Validation;
import com.careflow.model.PatientDetails;

import java.time.LocalDate;
import java.util.regex.Pattern;

/** Checks that patient details are complete and plausible. Has no state and no dependencies. */
public final class PatientValidator {

    private static final Pattern NAME = Pattern.compile("^[\\p{L} .'-]{2,80}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_AGE = 130;

    private PatientValidator() {
    }

    public static Validation validate(PatientDetails details, LocalDate today) {
        Validation v = new Validation();
        v.check(details.fullName() != null && NAME.matcher(details.fullName().trim()).matches(),
                "Enter the patient's full name (letters only, at least 2 characters).");
        v.check(isPhone(details.phone()), "Enter a valid phone number (7-15 digits).");
        v.check(Validation.isBlank(details.email()) || EMAIL.matcher(details.email().trim()).matches(),
                "The email address is not valid.");
        v.check(details.dateOfBirth() != null, "Date of birth is required.");
        if (details.dateOfBirth() != null) {
            v.check(!details.dateOfBirth().isAfter(today), "Date of birth cannot be in the future.");
            v.check(details.dateOfBirth().isAfter(today.minusYears(MAX_AGE)), "Date of birth is not plausible.");
        }
        v.check(details.gender() != null, "Select the patient's gender.");
        v.check(Validation.isBlank(details.emergencyContactPhone()) || isPhone(details.emergencyContactPhone()),
                "The emergency contact phone is not valid.");
        return v;
    }

    public static boolean isPhone(String phone) {
        if (phone == null || !PHONE.matcher(phone.trim()).matches()) {
            return false;
        }
        int digits = digitsOf(phone).length();
        return digits >= 7 && digits <= 15;
    }

    /** "+20 (100) 123-4567" becomes "201001234567", used to detect duplicates. */
    public static String digitsOf(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }
}
