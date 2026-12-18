package com.careflow.patterns.observer;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * <b>Observer pattern</b> - the subject.
 *
 * <p>Services publish an event after every successful change; views subscribe to the topics they
 * show (queue board, low-stock alerts, dashboard activity feed) and refresh themselves. Services
 * never know which views exist, so the business layer stays free of any UI code.</p>
 */
public final class EventBus {

    private final List<Subscription> subscriptions = new CopyOnWriteArrayList<>();

    /**
     * Registers {@code listener} for the given topics (all topics if none are given).
     *
     * @return a handle that removes the listener again when closed
     */
    public Subscription subscribe(HospitalEventListener listener, EventTopic... topics) {
        Set<EventTopic> wanted = topics.length == 0 ? EnumSet.allOf(EventTopic.class) : EnumSet.of(topics[0], topics);
        Subscription subscription = new Subscription(this, listener, wanted);
        subscriptions.add(subscription);
        return subscription;
    }

    public void publish(EventTopic topic, String message) {
        publish(new HospitalEvent(topic, message));
    }

    public void publish(HospitalEvent event) {
        for (Subscription subscription : subscriptions) {
            if (subscription.topics().contains(event.topic())) {
                subscription.listener().onEvent(event);
            }
        }
    }

    public int listenerCount() {
        return subscriptions.size();
    }

    void remove(Subscription subscription) {
        subscriptions.remove(subscription);
    }

    /** A registered listener; close it to stop receiving events. */
    public static final class Subscription implements AutoCloseable {

        private final EventBus bus;
        private final HospitalEventListener listener;
        private final Set<EventTopic> topics;

        private Subscription(EventBus bus, HospitalEventListener listener, Set<EventTopic> topics) {
            this.bus = bus;
            this.listener = listener;
            this.topics = topics;
        }

        HospitalEventListener listener() {
            return listener;
        }

        Set<EventTopic> topics() {
            return topics;
        }

        @Override
        public void close() {
            bus.remove(this);
        }
    }
}
