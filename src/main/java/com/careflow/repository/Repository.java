package com.careflow.repository;

import com.careflow.model.Identifiable;

/**
 * Read and write access to a collection of entities. Services depend on this abstraction, not
 * on the JSON file implementation (Dependency Inversion), so tests can use the in-memory version.
 */
public interface Repository<T extends Identifiable> extends ReadOnlyRepository<T> {

    /** Inserts or replaces the entity with the same id. */
    void save(T entity);

    /** @return whether an entity was removed */
    boolean deleteById(String id);
}
