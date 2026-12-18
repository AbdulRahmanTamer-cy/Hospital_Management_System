package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

/** Translucent call-out with an icon, a title, a message and an optional action on the right. */
public final class AlertBanner extends HBox {

    public AlertBanner(Tone tone, Ikon icon, String title, String message) {
        getStyleClass().addAll("banner", tone.css());
        StackPane iconBox = new StackPane(Icons.of(icon, 16, tone.iconClass()));
        iconBox.getStyleClass().add("banner-icon");
        VBox text = Ui.vbox(2, Ui.label(title, "banner-title"));
        if (message != null && !message.isBlank()) {
            text.getChildren().add(Ui.wrapping(message, "banner-message"));
        }
        getChildren().addAll(iconBox, Ui.grow(text));
    }

    public AlertBanner action(String label, Runnable onClick) {
        Button button = Ui.button(label, null, "btn-banner");
        button.setOnAction(e -> onClick.run());
        getChildren().add(button);
        return this;
    }
}
