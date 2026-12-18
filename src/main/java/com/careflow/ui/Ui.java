package com.careflow.ui;

import com.careflow.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;

/** Small factory methods that keep view code short and consistently styled. */
public final class Ui {

    private Ui() {
    }

    public static Label label(String text, String... styleClasses) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        return label;
    }

    public static Label wrapping(String text, String... styleClasses) {
        Label label = label(text, styleClasses);
        label.setWrapText(true);
        return label;
    }

    public static HBox hbox(double spacing, Node... children) {
        HBox box = new HBox(spacing, children);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    public static VBox vbox(double spacing, Node... children) {
        return new VBox(spacing, children);
    }

    public static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        VBox.setVgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    public static <T extends Node> T grow(T node) {
        HBox.setHgrow(node, Priority.ALWAYS);
        if (node instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return node;
    }

    public static Button button(String text, Ikon icon, String... styleClasses) {
        Button button = new Button(text);
        if (icon != null) {
            button.setGraphic(Icons.of(icon, 15));
        }
        button.getStyleClass().addAll(styleClasses);
        button.setFocusTraversable(false);
        return button;
    }

    public static Button primary(String text, Ikon icon) {
        return button(text, icon, "btn-primary");
    }

    public static Button outline(String text, Ikon icon) {
        return button(text, icon, "btn-outline");
    }

    public static Button ghost(String text, Ikon icon) {
        return button(text, icon, "btn-ghost");
    }

    public static Button danger(String text, Ikon icon) {
        return button(text, icon, "btn-danger");
    }

    public static Button iconButton(Ikon icon, String tooltip) {
        Button button = new Button();
        button.setGraphic(Icons.of(icon, 15));
        button.getStyleClass().addAll("btn-ghost", "btn-icon");
        button.setFocusTraversable(false);
        tooltip(button, tooltip);
        return button;
    }

    public static <T extends Node> T tooltip(T node, String text) {
        Tooltip tooltip = new Tooltip(text);
        tooltip.setShowDelay(Duration.millis(250));
        Tooltip.install(node, tooltip);
        return node;
    }

    /** Page title, subtitle and right aligned actions. */
    public static HBox pageHeader(String title, String subtitle, Node... actions) {
        VBox text = vbox(4, label(title, "page-title"), label(subtitle, "page-subtitle"));
        HBox header = hbox(10, text, spacer());
        header.getChildren().addAll(actions);
        header.setAlignment(Pos.BOTTOM_LEFT);
        return header;
    }

    public static VBox card(Node... children) {
        VBox card = new VBox(children);
        card.getStyleClass().add("card");
        return card;
    }

    /** A card without padding whose content (tables, lists) reaches the card edges. */
    public static VBox flushCard(Node header, Node... children) {
        VBox card = new VBox(header);
        card.getChildren().addAll(children);
        card.getStyleClass().addAll("card", "card-flush");
        return card;
    }

    public static HBox cardHeader(String title, String subtitle, Node... right) {
        VBox text = vbox(3, label(title, "card-title"));
        if (subtitle != null && !subtitle.isBlank()) {
            text.getChildren().add(label(subtitle, "card-subtitle"));
        }
        HBox header = hbox(10, text, spacer());
        header.getChildren().addAll(right);
        header.getStyleClass().add("card-header");
        return header;
    }

    public static Region divider() {
        Region line = new Region();
        line.getStyleClass().add("divider");
        return line;
    }

    /** Two-line cell: bold primary text over muted secondary text. */
    public static VBox twoLine(String primary, String secondary) {
        VBox box = vbox(2, label(primary, "cell-primary"));
        if (secondary != null && !secondary.isBlank()) {
            box.getChildren().add(label(secondary, "cell-secondary"));
        }
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
