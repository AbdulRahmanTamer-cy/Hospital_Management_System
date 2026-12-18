package com.careflow.patterns.strategy;

import java.util.List;

/** The available queue ordering strategies. */
public final class QueueStrategies {

    private static final List<QueueOrderingStrategy> ALL = List.of(
            new PriorityFirstStrategy(),
            new ArrivalOrderStrategy(),
            new FairWaitStrategy());

    private QueueStrategies() {
    }

    public static List<QueueOrderingStrategy> all() {
        return ALL;
    }

    /** The strategy with {@code key}, or priority-first if the key is unknown. */
    public static QueueOrderingStrategy byKey(String key) {
        return ALL.stream().filter(s -> s.key().equals(key)).findFirst().orElse(ALL.get(0));
    }
}
