package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** Text field with a leading search icon and an optional keyboard hint, styled as one control. */
public final class SearchInput extends HBox {

    private final TextField field = new TextField();

    public SearchInput(String prompt, double width) {
        getStyleClass().add("search-box");
        field.setPromptText(prompt);
        HBox.setHgrow(field, Priority.ALWAYS);
        getChildren().addAll(Icons.of(Feather.SEARCH, 14, "icon-muted"), field);
        setPrefWidth(width);
        setMaxWidth(width);
    }

    public SearchInput withHint(String keys) {
        getChildren().add(Ui.label(keys, "kbd"));
        return this;
    }

    /** Calls {@code onChange} with the new text whenever the user types. */
    public SearchInput onChange(Consumer<String> onChange) {
        field.textProperty().addListener((obs, old, text) -> onChange.accept(text));
        return this;
    }

    public TextField field() {
        return field;
    }

    public String text() {
        return field.getText() == null ? "" : field.getText();
    }
}
