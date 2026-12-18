package com.careflow.ui;

import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.patterns.observer.HospitalEventListener;
import javafx.application.Platform;

/**
 * Bridges the UI-free {@link EventBus} to JavaFX: listeners registered here always run on the
 * JavaFX application thread, whichever thread published the event.
 */
public final class FxEvents {

    private FxEvents() {
    }

    public static EventBus.Subscription subscribe(EventBus bus, HospitalEventListener listener, EventTopic... topics) {
        return bus.subscribe(event -> {
            if (Platform.isFxApplicationThread()) {
                listener.onEvent(event);
            } else {
                Platform.runLater(() -> listener.onEvent(event));
            }
        }, topics);
    }
}
