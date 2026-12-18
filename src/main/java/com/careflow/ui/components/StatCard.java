package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

/** KPI card: coloured header label with an icon, a large figure and a muted sub line. */
public final class StatCard extends VBox {

    private final Label value;
    private final HBox subLine;

    public StatCard(String title, Ikon icon, Tone tint) {
        getStyleClass().add("stat-card");
        if (tint != null && tint != Tone.NEUTRAL) {
            getStyleClass().add("tint-" + tint.css());
        }
        HBox header = Ui.hbox(8, Ui.label(title, "stat-label"), Ui.spacer());
        if (icon != null) {
            header.getChildren().add(Icons.of(icon, 15, tint == null ? "icon-muted" : tint.iconClass()));
        }
        value = Ui.label("-", "stat-value");
        subLine = Ui.hbox(6);
        getChildren().addAll(header, value, subLine);
        setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(this, Priority.ALWAYS);
    }

    public StatCard value(String text) {
        value.setText(text);
        return this;
    }

    /** Replaces the sub line with plain muted text. */
    public StatCard sub(String text) {
        subLine.getChildren().setAll(Ui.label(text, "stat-sub"));
        return this;
    }

    /** Replaces the sub line with a bold figure followed by muted text, e.g. "9 · this week". */
    public StatCard sub(String strong, String text) {
        subLine.getChildren().setAll(Ui.label(strong, "stat-sub-strong"), Ui.label(text, "stat-sub"));
        return this;
    }

    public StatCard subNodes(Node... nodes) {
        subLine.getChildren().setAll(nodes);
        return this;
    }
}
