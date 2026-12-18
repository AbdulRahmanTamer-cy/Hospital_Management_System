package com.careflow.patterns.strategy;

import com.careflow.enums.QueuePriority;
import com.careflow.model.QueueToken;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;

/**
 * Priority with ageing: every {@value #MINUTES_PER_LEVEL} minutes of waiting raises a patient by
 * one priority level, so normal patients are not starved on busy days. Urgent stays on top.
 */
public final class FairWaitStrategy implements QueueOrderingStrategy {

    public static final String KEY = "fair-wait";
    static final int MINUTES_PER_LEVEL = 30;

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "Fair wait (ageing)";
    }

    @Override
    public String description() {
        return "Like priority first, but each " + MINUTES_PER_LEVEL
                + " minutes of waiting raises a patient one level. Urgent always stays on top.";
    }

    @Override
    public Comparator<QueueToken> order(LocalDateTime now) {
        return Comparator.comparingDouble((QueueToken t) -> effectivePriority(t, now)).reversed()
                .thenComparing(QueueToken::getQueuedAt);
    }

    private double effectivePriority(QueueToken token, LocalDateTime now) {
        if (token.getPriority() == QueuePriority.URGENT) {
            return Double.MAX_VALUE;
        }
        long waited = Math.max(0, Duration.between(token.getQueuedAt(), now).toMinutes());
        double aged = token.getPriority().weight() + (double) waited / MINUTES_PER_LEVEL;
        // ageing never lifts a patient to the urgent level
        return Math.min(aged, QueuePriority.URGENT.weight() - 0.01);
    }
}
