package com.careflow.patterns.strategy;

import com.careflow.model.QueueToken;

import java.time.LocalDateTime;
import java.util.Comparator;

/** Urgent, then high, then normal; patients of equal priority are seen in arrival order. */
public final class PriorityFirstStrategy implements QueueOrderingStrategy {

    public static final String KEY = "priority-first";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "Priority first";
    }

    @Override
    public String description() {
        return "Urgent patients first, then high, then normal. Equal priority is first come, first served.";
    }

    @Override
    public Comparator<QueueToken> order(LocalDateTime now) {
        return Comparator.comparingInt((QueueToken t) -> t.getPriority().weight()).reversed()
                .thenComparing(QueueToken::getQueuedAt);
    }
}
