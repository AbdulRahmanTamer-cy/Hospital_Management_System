package com.careflow.repository;

import com.careflow.common.Result;
import com.careflow.exception.StorageException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Transactions implemented with snapshots: before the work runs, every participating repository
 * is snapshotted; if the work fails, the snapshots are restored. Nested calls join the outer
 * transaction.
 */
public final class SnapshotTransactionManager implements TransactionManager {

    private final List<Snapshotable> participants;
    private int depth;

    public SnapshotTransactionManager(List<? extends Snapshotable> participants) {
        this.participants = List.copyOf(participants);
    }

    @Override
    public synchronized <T> Result<T> inTransaction(Supplier<Result<T>> work) {
        if (depth > 0) {
            return work.get();
        }
        List<Object> snapshots = new ArrayList<>(participants.size());
        participants.forEach(p -> snapshots.add(p.snapshot()));
        depth++;
        try {
            Result<T> result = work.get();
            if (result.isFailure()) {
                rollback(snapshots);
            }
            return result;
        } catch (StorageException e) {
            rollback(snapshots);
            return Result.fail(e.getMessage() + ". No changes were made - please try again.");
        } catch (RuntimeException e) {
            rollback(snapshots);
            throw e;
        } finally {
            depth--;
        }
    }

    private void rollback(List<Object> snapshots) {
        for (int i = 0; i < participants.size(); i++) {
            participants.get(i).restore(snapshots.get(i));
        }
    }
}
