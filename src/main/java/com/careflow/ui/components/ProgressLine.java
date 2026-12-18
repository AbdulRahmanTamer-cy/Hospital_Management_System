package com.careflow.ui.components;

import javafx.geometry.Pos;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/** Thin rounded progress bar, e.g. a doctor's booked share of today's slots. */
public final class ProgressLine extends StackPane {

    public ProgressLine(double fraction, Tone tone, double width) {
        getStyleClass().add("progress-track");
        setAlignment(Pos.CENTER_LEFT);
        setMinSize(width, 6);
        setPrefSize(width, 6);
        setMaxSize(width, 6);
        Region fill = new Region();
        fill.getStyleClass().addAll("progress-fill", tone.css());
        double clamped = Math.max(0, Math.min(1, fraction));
        double fillWidth = clamped == 0 ? 0 : Math.max(6, width * clamped);
        fill.setMinSize(fillWidth, 6);
        fill.setPrefSize(fillWidth, 6);
        fill.setMaxSize(fillWidth, 6);
        getChildren().add(fill);
    }
}
