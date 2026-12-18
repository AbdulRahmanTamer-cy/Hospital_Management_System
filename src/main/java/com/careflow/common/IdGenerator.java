package com.careflow.common;

import java.util.Collection;

/**
 * Generates readable sequential identifiers such as {@code P-1001} by looking at the ids that
 * already exist. Deriving the next id from stored data means no separate counter file can drift
 * out of sync with the records.
 */
public final class IdGenerator {

    private IdGenerator() {
    }

    /**
     * @param prefix   id prefix including the dash, e.g. {@code "P-"}
     * @param firstId  number used when no id exists yet
     * @param existing ids already in use
     * @param digits   minimum number of digits (zero padded)
     */
    public static String next(String prefix, int firstId, Collection<String> existing, int digits) {
        long max = firstId - 1L;
        for (String id : existing) {
            if (id != null && id.startsWith(prefix)) {
                try {
                    max = Math.max(max, Long.parseLong(id.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // ids with a non numeric suffix do not take part in numbering
                }
            }
        }
        return prefix + String.format("%0" + digits + "d", max + 1);
    }
}
