package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import org.kordamp.ikonli.Ikon;

/** Friendly placeholder shown when a list or table has nothing to display. */
public final class EmptyState extends VBox {

    public EmptyState(Ikon icon, String title, String message, Node... actions) {
        getStyleClass().add("empty-state");
        StackPane iconBox = new StackPane(Icons.of(icon, 20, "icon-muted"));
        iconBox.getStyleClass().add("empty-icon");
        Label messageLabel = Ui.wrapping(message, "empty-message");
        messageLabel.setMaxWidth(340);
        messageLabel.setAlignment(Pos.CENTER);
        messageLabel.setTextAlignment(TextAlignment.CENTER);
        getChildren().addAll(iconBox, Ui.label(title, "empty-title"), messageLabel);
        if (actions.length > 0) {
            HBox row = Ui.hbox(8, actions);
            row.setAlignment(Pos.CENTER);
            getChildren().add(row);
        }
    }
}
