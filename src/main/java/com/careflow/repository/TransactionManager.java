package com.careflow.repository;

import com.careflow.common.Result;

import java.util.function.Supplier;

/** Runs a multi-step operation so that it either fully succeeds or leaves no trace. */
public interface TransactionManager {

    /**
     * Runs {@code work}. If it returns a failure, or a storage error occurs, every change made by
     * it is undone.
     */
    <T> Result<T> inTransaction(Supplier<Result<T>> work);
}
