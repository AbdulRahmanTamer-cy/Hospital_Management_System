package com.careflow.ui.components;

import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.PrescriptionStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.enums.Role;
import com.careflow.enums.StockStatus;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.shape.Circle;

/** Pill shaped status label with a coloured dot, e.g. "• Completed". */
public final class StatusBadge extends HBox {

    public StatusBadge(String text, Tone tone) {
        this(text, tone, true);
    }

    public StatusBadge(String text, Tone tone, boolean withDot) {
        getStyleClass().addAll("badge", tone.css());
        setAlignment(Pos.CENTER_LEFT);
        if (withDot) {
            Circle dot = new Circle(3);
            dot.getStyleClass().add("badge-dot");
            getChildren().add(dot);
        }
        Label label = new Label(text);
        label.getStyleClass().add("badge-text");
        getChildren().add(label);
        label.setMinWidth(USE_PREF_SIZE);
        setMinWidth(USE_PREF_SIZE);
        setMaxWidth(USE_PREF_SIZE);
        setMaxHeight(USE_PREF_SIZE);
    }

    public static StatusBadge of(AppointmentStatus status) {
        Tone tone = switch (status) {
            case BOOKED -> Tone.BLUE;
            case CHECKED_IN -> Tone.AMBER;
            case IN_PROGRESS -> Tone.VIOLET;
            case COMPLETED -> Tone.EMERALD;
            case CANCELLED -> Tone.ROSE;
            case NO_SHOW -> Tone.NEUTRAL;
        };
        return new StatusBadge(status.label(), tone);
    }

    public static StatusBadge of(QueueStatus status) {
        Tone tone = switch (status) {
            case WAITING -> Tone.AMBER;
            case CALLED -> Tone.BLUE;
            case IN_CONSULTATION -> Tone.VIOLET;
            case DONE -> Tone.EMERALD;
            case NO_SHOW -> Tone.NEUTRAL;
        };
        return new StatusBadge(status.label(), tone);
    }

    public static StatusBadge of(QueuePriority priority) {
        Tone tone = switch (priority) {
            case NORMAL -> Tone.NEUTRAL;
            case HIGH -> Tone.AMBER;
            case URGENT -> Tone.ROSE;
        };
        return new StatusBadge(priority.label(), tone);
    }

    public static StatusBadge of(InvoiceState state) {
        Tone tone = switch (state) {
            case UNPAID -> Tone.ROSE;
            case PARTIALLY_PAID -> Tone.AMBER;
            case PAID -> Tone.EMERALD;
        };
        return new StatusBadge(state.label(), tone);
    }

    public static StatusBadge of(StockStatus status) {
        Tone tone = switch (status) {
            case IN_STOCK -> Tone.EMERALD;
            case LOW_STOCK -> Tone.AMBER;
            case OUT_OF_STOCK -> Tone.ROSE;
        };
        return new StatusBadge(status.label(), tone);
    }

    public static StatusBadge of(PrescriptionStatus status) {
        Tone tone = switch (status) {
            case PENDING -> Tone.BLUE;
            case PARTIALLY_DISPENSED -> Tone.AMBER;
            case DISPENSED -> Tone.EMERALD;
            case REJECTED -> Tone.ROSE;
        };
        return new StatusBadge(status.label(), tone);
    }

    public static StatusBadge of(Role role) {
        Tone tone = switch (role) {
            case ADMINISTRATOR -> Tone.VIOLET;
            case RECEPTIONIST -> Tone.BLUE;
            case DOCTOR -> Tone.EMERALD;
            case PHARMACIST -> Tone.AMBER;
            case ACCOUNTANT -> Tone.ROSE;
        };
        return new StatusBadge(role.label(), tone, false);
    }

    public static StatusBadge active(boolean active) {
        return active ? new StatusBadge("Active", Tone.EMERALD) : new StatusBadge("Inactive", Tone.NEUTRAL);
    }
}
