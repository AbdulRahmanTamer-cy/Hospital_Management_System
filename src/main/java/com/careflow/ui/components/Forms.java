package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Helpers for building consistent forms: labelled fields, rows and typed inputs. */
public final class Forms {

    private static final Pattern DECIMAL = Pattern.compile("\\d{0,7}([.]\\d{0,2})?");
    private static final Pattern INTEGER = Pattern.compile("\\d{0,6}");

    private Forms() {
    }

    /** Label above a control. */
    public static VBox field(String label, Node control) {
        return field(label, control, null);
    }

    public static VBox field(String label, Node control, String hint) {
        VBox box = Ui.vbox(6, Ui.label(label, "field-label"), control);
        if (hint != null) {
            box.getChildren().add(Ui.wrapping(hint, "field-hint"));
        }
        if (control instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return box;
    }

    /** Places fields side by side with equal widths. */
    public static HBox row(Node... fields) {
        HBox row = new HBox(12, fields);
        for (Node field : fields) {
            HBox.setHgrow(field, Priority.ALWAYS);
            if (field instanceof Region region) {
                region.setMaxWidth(Double.MAX_VALUE);
                region.setPrefWidth(10);
            }
        }
        return row;
    }

    public static TextField text(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    public static TextField text(String prompt, String value) {
        TextField field = text(prompt);
        field.setText(value == null ? "" : value);
        return field;
    }

    /** Text field that only accepts amounts with up to two decimals. */
    public static TextField decimal(String prompt) {
        TextField field = text(prompt);
        field.setTextFormatter(new TextFormatter<>(change -> DECIMAL.matcher(change.getControlNewText()).matches() ? change : null));
        return field;
    }

    /** Text field that only accepts whole numbers. */
    public static TextField integer(String prompt) {
        TextField field = text(prompt);
        field.setTextFormatter(new TextFormatter<>(change -> INTEGER.matcher(change.getControlNewText()).matches() ? change : null));
        return field;
    }

    public static BigDecimal decimalValue(TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        if (text.isEmpty() || ".".equals(text)) {
            return null;
        }
        return new BigDecimal(text);
    }

    public static Integer integerValue(TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        return text.isEmpty() ? null : Integer.parseInt(text);
    }

    /**
     * The date in a date picker, including a date the user typed but did not confirm with Enter.
     * Returns {@code null} when the text is empty or not a valid date.
     */
    public static LocalDate dateValue(DatePicker picker) {
        String typed = picker.getEditor().getText();
        if (typed == null || typed.isBlank()) {
            return null;
        }
        try {
            LocalDate parsed = picker.getConverter().fromString(typed.trim());
            picker.setValue(parsed);
            return parsed;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Combo box whose items are displayed with {@code toText}. */
    public static <T> ComboBox<T> combo(Iterable<T> items, Function<T, String> toText, String prompt) {
        ComboBox<T> combo = new ComboBox<>();
        items.forEach(combo.getItems()::add);
        combo.setPromptText(prompt);
        Callback<ListView<T>, ListCell<T>> factory = list -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : toText.apply(item));
            }
        };
        combo.setCellFactory(factory);
        combo.setButtonCell(factory.call(null));
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setVisibleRowCount(8);
        return combo;
    }
}
