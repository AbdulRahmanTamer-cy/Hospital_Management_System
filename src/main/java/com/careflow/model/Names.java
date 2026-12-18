package com.careflow.model;

/** Small helpers for displaying people's names. */
public final class Names {

    private Names() {
    }

    /** "Mona Hassan" becomes "MH"; titles such as "Dr." are skipped. */
    public static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        StringBuilder initials = new StringBuilder();
        for (String part : fullName.trim().split("\\s+")) {
            if (part.endsWith(".") || initials.length() == 2) {
                continue;
            }
            initials.append(Character.toUpperCase(part.charAt(0)));
        }
        return initials.isEmpty() ? "?" : initials.toString();
    }
}
