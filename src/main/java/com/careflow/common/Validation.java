package com.careflow.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects validation messages so a form can report every problem at once.
 *
 * <pre>{@code
 * Validation v = new Validation();
 * v.check(!name.isBlank(), "Name is required.");
 * if (v.hasErrors()) return v.toFailure();
 * }</pre>
 */
public final class Validation {

    private final List<String> errors = new ArrayList<>();

    /** Records {@code message} when {@code condition} is false. */
    public Validation check(boolean condition, String message) {
        if (!condition) {
            errors.add(message);
        }
        return this;
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public <T> Result<T> toFailure() {
        return Result.fail(String.join("\n", errors));
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
