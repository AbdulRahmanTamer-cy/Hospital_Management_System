package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.model.SystemSettings;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.patterns.strategy.QueueOrderingStrategy;
import com.careflow.patterns.strategy.QueueStrategies;
import com.careflow.repository.Repository;

/** Reads and changes hospital-wide settings such as the active queue strategy. */
public final class SettingsService {

    private final Repository<SystemSettings> settings;
    private final AccessGuard access;
    private final EventBus events;
    private final ActivityLog activity;

    public SettingsService(Repository<SystemSettings> settings, AccessGuard access, EventBus events, ActivityLog activity) {
        this.settings = settings;
        this.access = access;
        this.events = events;
        this.activity = activity;
    }

    public SystemSettings current() {
        return settings.findById(SystemSettings.SINGLETON_ID).orElseGet(SystemSettings::new);
    }

    public QueueOrderingStrategy queueStrategy() {
        return QueueStrategies.byKey(current().getQueueStrategy());
    }

    public Result<SystemSettings> update(String hospitalName, String queueStrategyKey, int maxMissedCalls) {
        access.require(Permission.MANAGE_SETTINGS);
        Validation v = new Validation()
                .check(!Validation.isBlank(hospitalName), "Hospital name is required.")
                .check(QueueStrategies.all().stream().anyMatch(s -> s.key().equals(queueStrategyKey)),
                        "Choose a valid queue strategy.")
                .check(maxMissedCalls >= 1 && maxMissedCalls <= 5, "Missed calls before no-show must be between 1 and 5.");
        if (v.hasErrors()) {
            return v.toFailure();
        }
        SystemSettings updated = current();
        boolean strategyChanged = !updated.getQueueStrategy().equals(queueStrategyKey);
        updated.setHospitalName(hospitalName.trim());
        updated.setQueueStrategy(queueStrategyKey);
        updated.setMaxMissedCalls(maxMissedCalls);
        settings.save(updated);
        activity.record(ActivityCategory.SYSTEM, "Settings updated"
                + (strategyChanged ? " - queue now uses " + QueueStrategies.byKey(queueStrategyKey).displayName() : ""));
        events.publish(EventTopic.SETTINGS, "Settings saved");
        if (strategyChanged) {
            events.publish(EventTopic.QUEUE, "Queue strategy changed");
        }
        return Result.ok(updated);
    }
}
