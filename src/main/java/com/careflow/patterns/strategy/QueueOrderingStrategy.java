package com.careflow.patterns.strategy;

import com.careflow.model.QueueToken;

import java.time.LocalDateTime;
import java.util.Comparator;

/**
 * <b>Strategy pattern</b> - decides who is called next from a doctor's waiting queue.
 *
 * <p>Hospitals triage differently, so the rule is pluggable: administrators pick a strategy in
 * Settings and the queue service uses it without knowing which one it is. Adding a new rule means
 * adding a class, not editing the queue logic (Open/Closed Principle).</p>
 */
public interface QueueOrderingStrategy {

    /** Stable identifier stored in the settings file. */
    String key();

    String displayName();

    String description();

    /** Ordering of waiting tokens at time {@code now}; the first token is called next. */
    Comparator<QueueToken> order(LocalDateTime now);
}
