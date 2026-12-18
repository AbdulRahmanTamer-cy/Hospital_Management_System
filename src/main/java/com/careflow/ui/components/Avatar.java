package com.careflow.ui.components;

import com.careflow.model.Names;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

/** Circular avatar with initials; the tint is derived from the name so it is stable. */
public final class Avatar extends StackPane {

    public Avatar(String fullName, double size) {
        getStyleClass().addAll("avatar", "tone-" + Math.floorMod(fullName == null ? 0 : fullName.hashCode(), 6));
        if (size >= 44) {
            getStyleClass().add("lg");
        }
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);
        setAlignment(Pos.CENTER);
        getChildren().add(new Label(Names.initials(fullName)));
    }

    public Avatar(String fullName) {
        this(fullName, 30);
    }
}
