package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextInputControl;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.List;

/**
 * Hosts modal dialogs and toast notifications above a screen.
 *
 * <p>Opening a dialog blurs the screen behind a dark scrim; toasts slide in at the bottom right
 * and disappear on their own.</p>
 */
public final class Overlay {

    /** Kind of toast notification. */
    public enum ToastKind {
        SUCCESS(Feather.CHECK_CIRCLE, Tone.EMERALD),
        ERROR(Feather.X_CIRCLE, Tone.ROSE),
        WARNING(Feather.ALERT_TRIANGLE, Tone.AMBER),
        INFO(Feather.INFO, Tone.BLUE);

        private final Feather icon;
        private final Tone tone;

        ToastKind(Feather icon, Tone tone) {
            this.icon = icon;
            this.tone = tone;
        }
    }

    private final StackPane host;
    private final Node content;
    private final VBox toasts = new VBox();
    private final List<StackPane> layers = new ArrayList<>();

    public Overlay(StackPane host, Node content) {
        this.host = host;
        this.content = content;
        toasts.getStyleClass().add("toast-stack");
        toasts.setPickOnBounds(false);
        toasts.setAlignment(Pos.BOTTOM_RIGHT);
        host.getChildren().add(toasts);
    }

    public void open(ModalDialog dialog) {
        StackPane scrim = new StackPane(dialog);
        scrim.getStyleClass().add("modal-scrim");
        scrim.setAlignment(Pos.CENTER);
        // Size to content, but never taller than the window (the body then scrolls).
        dialog.setMaxHeight(Region.USE_PREF_SIZE);
        scrim.setPadding(new Insets(32));
        scrim.setOnMouseClicked(e -> {
            if (e.getTarget() == scrim && dialog.isDismissable()) {
                close(dialog, scrim);
            }
        });
        scrim.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE && dialog.isDismissable()) {
                close(dialog, scrim);
            }
        });
        dialog.onClose(() -> close(dialog, scrim));

        layers.add(scrim);
        host.getChildren().add(host.getChildren().indexOf(toasts), scrim);
        content.setEffect(new GaussianBlur(9));

        scrim.setOpacity(0);
        dialog.setScaleX(0.97);
        dialog.setScaleY(0.97);
        FadeTransition fade = new FadeTransition(Duration.millis(140), scrim);
        fade.setToValue(1);
        ScaleTransition scale = new ScaleTransition(Duration.millis(160), dialog);
        scale.setToX(1);
        scale.setToY(1);
        new ParallelTransition(fade, scale).play();

        scrim.requestFocus();
        focusFirstInput(dialog);
    }

    private void close(ModalDialog dialog, StackPane scrim) {
        if (!layers.remove(scrim)) {
            return;
        }
        host.getChildren().remove(scrim);
        if (layers.isEmpty()) {
            content.setEffect(null);
        }
    }

    public boolean hasOpenDialog() {
        return !layers.isEmpty();
    }

    public void toast(ToastKind kind, String title, String message) {
        VBox text = Ui.vbox(3, Ui.label(title, "toast-title"));
        if (message != null && !message.isBlank()) {
            text.getChildren().add(Ui.wrapping(message, "toast-message"));
        }
        Button close = Ui.iconButton(Feather.X, "Dismiss");
        close.getStyleClass().add("btn-sm");
        HBox toast = Ui.hbox(10, Icons.of(kind.icon, 17, kind.tone.iconClass()), Ui.grow(text), close);
        toast.setAlignment(Pos.TOP_LEFT);
        toast.getStyleClass().add("toast");
        toast.setMaxWidth(380);
        close.setOnAction(e -> toasts.getChildren().remove(toast));

        toasts.getChildren().add(toast);
        if (toasts.getChildren().size() > 4) {
            toasts.getChildren().remove(0);
        }

        toast.setOpacity(0);
        toast.setTranslateY(12);
        FadeTransition in = new FadeTransition(Duration.millis(180), toast);
        in.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(180), toast);
        slide.setToY(0);
        FadeTransition out = new FadeTransition(Duration.millis(260), toast);
        out.setToValue(0);
        out.setOnFinished(e -> toasts.getChildren().remove(toast));
        new SequentialTransition(new ParallelTransition(in, slide),
                new PauseTransition(Duration.seconds(kind == ToastKind.ERROR ? 6 : 3.8)), out).play();
    }

    public void success(String title, String message) {
        toast(ToastKind.SUCCESS, title, message);
    }

    public void error(String title, String message) {
        toast(ToastKind.ERROR, title, message);
    }

    private static void focusFirstInput(Node node) {
        Platform.runLater(() -> {
            Node input = node.lookup(".text-field");
            if (input instanceof TextInputControl text && !text.isDisabled() && text.isEditable()) {
                text.requestFocus();
            }
        });
    }
}
