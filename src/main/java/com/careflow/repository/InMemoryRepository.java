package com.careflow.repository;

import com.careflow.exception.StorageException;
import com.careflow.model.Identifiable;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Repository that keeps its entities in memory.
 *
 * <p>Entities are stored as JSON trees rather than live objects. Every read returns a fresh copy,
 * so changing an object has no effect until it is saved - exactly like a database - and a
 * snapshot is simply a copy of the map.</p>
 *
 * <p>Used directly in tests and as the base of {@link JsonFileRepository}.</p>
 */
public class InMemoryRepository<T extends Identifiable> implements Repository<T>, Snapshotable {

    private final Map<String, JsonElement> rows = new LinkedHashMap<>();
    private final Class<T> type;
    private final JsonCodec codec;

    public InMemoryRepository(Class<T> type, JsonCodec codec) {
        this.type = type;
        this.codec = codec;
    }

    @Override
    public synchronized Optional<T> findById(String id) {
        JsonElement row = id == null ? null : rows.get(id);
        return Optional.ofNullable(row).map(json -> codec.fromTree(json, type));
    }

    @Override
    public synchronized List<T> findAll() {
        List<T> all = new ArrayList<>(rows.size());
        rows.values().forEach(json -> all.add(codec.fromTree(json, type)));
        return all;
    }

    @Override
    public synchronized List<String> ids() {
        return List.copyOf(rows.keySet());
    }

    @Override
    public synchronized int count() {
        return rows.size();
    }

    @Override
    public synchronized void save(T entity) {
        Objects.requireNonNull(entity.getId(), "entity id");
        JsonElement previous = rows.put(entity.getId(), codec.toTree(entity, type));
        try {
            persist();
        } catch (StorageException e) {
            // keep memory and disk in agreement when the write fails
            if (previous == null) {
                rows.remove(entity.getId());
            } else {
                rows.put(entity.getId(), previous);
            }
            throw e;
        }
    }

    @Override
    public synchronized void saveAll(Collection<T> entities) {
        Map<String, JsonElement> before = new LinkedHashMap<>(rows);
        entities.forEach(e -> rows.put(Objects.requireNonNull(e.getId(), "entity id"), codec.toTree(e, type)));
        try {
            persist();
        } catch (StorageException e) {
            rows.clear();
            rows.putAll(before);
            throw e;
        }
    }

    @Override
    public synchronized boolean deleteById(String id) {
        JsonElement previous = rows.remove(id);
        if (previous == null) {
            return false;
        }
        try {
            persist();
        } catch (StorageException e) {
            rows.put(id, previous);
            throw e;
        }
        return true;
    }

    @Override
    public synchronized Object snapshot() {
        return new LinkedHashMap<>(rows);
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized void restore(Object snapshot) {
        rows.clear();
        rows.putAll((Map<String, JsonElement>) snapshot);
        try {
            persist();
        } catch (StorageException ignored) {
            // memory is restored; the failed write never replaced the file on disk
        }
    }

    /** Called after every change. The in-memory repository has nothing to write. */
    protected void persist() {
    }

    /** Puts a row loaded from storage into memory without triggering a write. */
    protected void putLoaded(String id, JsonElement json) {
        rows.put(id, json);
    }

    protected List<JsonElement> rows() {
        return List.copyOf(rows.values());
    }

    protected Class<T> type() {
        return type;
    }

    protected JsonCodec codec() {
        return codec;
    }
}
