package com.careflow.repository;

import com.careflow.model.Identifiable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Read access to a collection of entities.
 *
 * <p>Split from {@link Repository} (Interface Segregation): reporting and lookup code only needs
 * to read, so it depends on this narrower interface and cannot modify data by accident.</p>
 *
 * <p>Every call returns fresh copies; changes only become visible after {@code save}.</p>
 */
public interface ReadOnlyRepository<T extends Identifiable> {

    Optional<T> findById(String id);

    List<T> findAll();

    default List<T> findWhere(Predicate<T> condition) {
        return findAll().stream().filter(condition).toList();
    }

    default boolean existsById(String id) {
        return id != null && findById(id).isPresent();
    }

    /** Ids of every stored entity, used to generate the next id. */
    List<String> ids();

    int count();
}
