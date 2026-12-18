package com.careflow.ui.views;

import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.FxEvents;
import com.careflow.ui.ViewContext;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class of every screen.
 *
 * <p>A view builds its node once and redraws its data in {@link #refresh()}. Views register for
 * live updates with {@link #refreshOn(EventTopic...)} (Observer pattern); bursts of events are
 * coalesced into a single refresh, and all subscriptions are released in {@link #dispose()}
 * when the user navigates away.</p>
 */
public abstract class View {

    protected final ViewContext ctx;
    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();
    private final List<Timeline> timers = new ArrayList<>();
    private boolean refreshQueued;
    private boolean disposed;

    protected View(ViewContext ctx) {
        this.ctx = ctx;
    }

    /** Creates the view's node. Called once. */
    public abstract Node build();

    /** Re-reads data and updates the view. */
    protected void refresh() {
    }

    protected final void refreshOn(EventTopic... topics) {
        subscriptions.add(FxEvents.subscribe(ctx.app().events(), event -> requestRefresh(), topics));
    }

    /** Refreshes periodically, e.g. so waiting times keep counting up. */
    protected final void refreshEvery(Duration interval) {
        Timeline timeline = new Timeline(new KeyFrame(interval, e -> requestRefresh()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
        timers.add(timeline);
    }

    protected final void requestRefresh() {
        if (refreshQueued || disposed) {
            return;
        }
        refreshQueued = true;
        Platform.runLater(() -> {
            refreshQueued = false;
            if (!disposed) {
                refresh();
            }
        });
    }

    public void dispose() {
        disposed = true;
        subscriptions.forEach(EventBus.Subscription::close);
        subscriptions.clear();
        timers.forEach(Timeline::stop);
        timers.clear();
    }

    /** Standard page container with consistent padding and spacing. */
    protected static VBox page(Node... children) {
        VBox page = new VBox(children);
        page.getStyleClass().add("page");
        return page;
    }
}
