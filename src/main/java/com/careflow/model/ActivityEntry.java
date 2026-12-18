package com.careflow.model;

import com.careflow.enums.ActivityCategory;

import java.time.LocalDateTime;

/** A line in the hospital's activity feed, e.g. "Mona Hassan checked in (A-014)". */
public record ActivityEntry(String id, LocalDateTime timestamp, ActivityCategory category,
                            String message, String actor) implements Identifiable {

    @Override
    public String getId() {
        return id;
    }
}
