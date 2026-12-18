package com.careflow.repository;

import com.careflow.exception.StorageException;
import com.careflow.model.Identifiable;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Repository persisted as a JSON array in a single file.
 *
 * <ul>
 *   <li><b>Atomic writes</b> - data is written to a temporary file which then replaces the real
 *       file in one move, so a crash mid-write never leaves a half written file.</li>
 *   <li><b>Corruption recovery</b> - unreadable records are skipped, the original file is kept as
 *       a {@code .corrupt-*} backup, and a warning is reported instead of crashing.</li>
 * </ul>
 */
public class JsonFileRepository<T extends Identifiable> extends InMemoryRepository<T> {

    private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path file;
    private String loadWarning;

    /**
     * @throws StorageException if the file exists but cannot be read at all
     */
    public JsonFileRepository(Path file, Class<T> type, JsonCodec codec) {
        super(type, codec);
        this.file = file;
        load();
    }

    /** A message describing data that had to be skipped while loading, if any. */
    public Optional<String> loadWarning() {
        return Optional.ofNullable(loadWarning);
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Cannot read " + file.getFileName(), e);
        }
        if (text.isBlank()) {
            return;
        }

        JsonArray array;
        try {
            array = JsonParser.parseString(text).getAsJsonArray();
        } catch (RuntimeException e) {
            backUpCorruptFile();
            loadWarning = file.getFileName() + " was corrupted and could not be read. It was moved aside and "
                    + "the list starts empty.";
            return;
        }

        int skipped = 0;
        for (JsonElement row : array) {
            try {
                T entity = codec().fromTree(row, type());
                if (entity == null || entity.getId() == null) {
                    skipped++;
                } else {
                    putLoaded(entity.getId(), row);
                }
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        if (skipped > 0) {
            backUpCorruptFile();
            loadWarning = skipped + " damaged record(s) in " + file.getFileName()
                    + " were skipped. The original file was kept as a backup.";
        }
    }

    private void backUpCorruptFile() {
        Path backup = file.resolveSibling(file.getFileName() + ".corrupt-" + LocalDateTime.now().format(BACKUP_STAMP));
        try {
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // the warning shown to the user still explains what happened
        }
    }

    @Override
    protected void persist() {
        JsonArray array = new JsonArray();
        rows().forEach(array::add);
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temp, codec().toText(array), StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new StorageException("Could not save " + file.getFileName(), e);
        }
    }
}
