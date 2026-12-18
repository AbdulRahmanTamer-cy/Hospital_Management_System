package com.careflow.patterns.strategy;

import com.careflow.enums.QueuePriority;
import com.careflow.model.QueueToken;

import java.time.LocalDateTime;
import java.util.Comparator;

/** Strict first come, first served. Only urgent cases may jump the line. */
public final class ArrivalOrderStrategy implements QueueOrderingStrategy {

    public static final String KEY = "arrival-order";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "Arrival order";
    }

    @Override
    public String description() {
        return "Patients are seen in the order they joined the queue. Only urgent cases jump the line.";
    }

    @Override
    public Comparator<QueueToken> order(LocalDateTime now) {
        return Comparator.comparing((QueueToken t) -> t.getPriority() != QueuePriority.URGENT)
                .thenComparing(QueueToken::getQueuedAt);
    }
}
