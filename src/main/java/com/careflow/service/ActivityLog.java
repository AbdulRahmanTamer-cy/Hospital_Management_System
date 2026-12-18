package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.enums.ActivityCategory;
import com.careflow.model.ActivityEntry;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Records what happened in the hospital and notifies the dashboard's activity feed. */
public final class ActivityLog {

    private static final int MAX_ENTRIES = 500;

    private final Repository<ActivityEntry> entries;
    private final EventBus events;
    private final Clock clock;
    private final AccessGuard access;

    public ActivityLog(Repository<ActivityEntry> entries, EventBus events, Clock clock, AccessGuard access) {
        this.entries = entries;
        this.events = events;
        this.clock = clock;
        this.access = access;
    }

    public void record(ActivityCategory category, String message) {
        record(category, message, LocalDateTime.now(clock));
    }

    /** Records an entry at a specific time (used when seeding demo data). */
    public void record(ActivityCategory category, String message, LocalDateTime at) {
        String id = IdGenerator.next("ACT-", 1, entries.ids(), 6);
        entries.save(new ActivityEntry(id, at, category, message, access.actorName()));
        trim();
        events.publish(EventTopic.ACTIVITY, message);
    }

    /** Newest entries first. */
    public List<ActivityEntry> recent(int limit) {
        return entries.findAll().stream()
                .sorted(Comparator.comparing(ActivityEntry::timestamp).reversed())
                .limit(limit)
                .toList();
    }

    private void trim() {
        if (entries.count() <= MAX_ENTRIES) {
            return;
        }
        entries.findAll().stream()
                .sorted(Comparator.comparing(ActivityEntry::timestamp))
                .limit(entries.count() - MAX_ENTRIES)
                .forEach(old -> entries.deleteById(old.id()));
    }
}
