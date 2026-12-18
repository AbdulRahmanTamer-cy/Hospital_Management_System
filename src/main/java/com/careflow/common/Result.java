package com.careflow.common;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;

/**
 * Outcome of a business operation: either a value or a human readable reason for failure.
 *
 * <p>CareFlow uses {@code Result} for ordinary rule violations (invalid input, double booking,
 * insufficient stock...) so that exceptions are reserved for truly exceptional failures such as
 * storage errors or unauthorized access.</p>
 *
 * @param <T> type of the value carried on success
 */
public final class Result<T> {

    private final T value;
    private final String error;

    private Result(T value, String error) {
        this.value = value;
        this.error = error;
    }

    public static <T> Result<T> ok(T value) {
        return new Result<>(value, null);
    }

    public static Result<Void> ok() {
        return new Result<>(null, null);
    }

    public static <T> Result<T> fail(String error) {
        Objects.requireNonNull(error, "error");
        return new Result<>(null, error);
    }

    public boolean isOk() {
        return error == null;
    }

    public boolean isFailure() {
        return error != null;
    }

    /** Returns the value of a successful result. */
    public T value() {
        if (isFailure()) {
            throw new NoSuchElementException("Result is a failure: " + error);
        }
        return value;
    }

    public String error() {
        return error;
    }

    /** Re-types a failure so it can be returned from a method with a different value type. */
    public <U> Result<U> castFailure() {
        if (isOk()) {
            throw new IllegalStateException("Result is not a failure");
        }
        return fail(error);
    }

    public <U> Result<U> map(Function<T, U> mapper) {
        return isOk() ? ok(mapper.apply(value)) : fail(error);
    }

    public <U> Result<U> flatMap(Function<T, Result<U>> mapper) {
        return isOk() ? mapper.apply(value) : fail(error);
    }

    @Override
    public String toString() {
        return isOk() ? "Ok(" + value + ")" : "Fail(" + error + ")";
    }
}
