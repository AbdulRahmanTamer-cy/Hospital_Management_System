package com.careflow.ui.components;

import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Segmented control ("tabs" in shadcn style). Holds one value per segment and reports the
 * selected value.
 */
public final class Segmented<T> extends HBox {

    private final List<Button> buttons = new ArrayList<>();
    private final List<T> values = new ArrayList<>();
    private Consumer<T> onSelect = v -> { };
    private T selected;

    public Segmented() {
        getStyleClass().add("segmented");
        setMaxWidth(USE_PREF_SIZE);
    }

    public Segmented<T> add(String label, T value) {
        Button button = new Button(label);
        button.getStyleClass().add("segment");
        button.setFocusTraversable(false);
        button.setOnAction(e -> select(value));
        buttons.add(button);
        values.add(value);
        getChildren().add(button);
        if (selected == null) {
            select(value, false);
        }
        return this;
    }

    public Segmented<T> onSelect(Consumer<T> handler) {
        this.onSelect = handler;
        return this;
    }

    public void select(T value) {
        select(value, true);
    }

    private void select(T value, boolean notify) {
        selected = value;
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).getStyleClass().remove("selected");
            if (values.get(i).equals(value)) {
                buttons.get(i).getStyleClass().add("selected");
            }
        }
        if (notify) {
            onSelect.accept(value);
        }
    }

    public T selected() {
        return selected;
    }
}
