package com.careflow.ui.components;

import com.careflow.ui.Ui;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

/**
 * Dialog card shown by {@link Overlay} above a blurred, dimmed background.
 *
 * <pre>{@code
 * ModalDialog dialog = new ModalDialog("Register patient", "All fields marked * are required", 560);
 * dialog.body(form);
 * dialog.cancelAction();
 * dialog.primaryAction("Register", () -> { ... dialog.close(); });
 * overlay.open(dialog);
 * }</pre>
 */
public final class ModalDialog extends VBox {

    private final VBox body = new VBox();
    private final HBox footer = new HBox();
    private final HBox footerLeft = new HBox(8);
    private final HBox footerActions = new HBox(8);
    private final VBox errorBox = new VBox();
    private Runnable closer = () -> { };
    private boolean dismissable = true;

    public ModalDialog(String title, String subtitle, double width) {
        getStyleClass().add("modal");
        setPrefWidth(width);
        setMaxWidth(width);
        setMinWidth(Math.min(width, 380));

        VBox header = Ui.vbox(4, Ui.label(title, "modal-title"));
        if (subtitle != null && !subtitle.isBlank()) {
            header.getChildren().add(Ui.wrapping(subtitle, "page-subtitle"));
        }
        Button close = Ui.iconButton(Feather.X, "Close");
        close.setOnAction(e -> close());
        HBox top = Ui.hbox(8, Ui.grow(header), close);
        top.setAlignment(Pos.TOP_LEFT);
        top.getStyleClass().add("modal-header");

        body.getStyleClass().add("modal-body");
        body.getChildren().add(errorBox);
        errorBox.setManaged(false);
        errorBox.setVisible(false);

        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        // Ask for exactly the content's height so short dialogs never show a scrollbar; the
        // overlay still caps the dialog at the window height, and then the body scrolls.
        scroll.prefViewportHeightProperty().bind(body.heightProperty());
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        Runnable updateScrollBar = () -> scroll.setVbarPolicy(body.getHeight() > scroll.getViewportBounds().getHeight() + 1
                ? ScrollPane.ScrollBarPolicy.AS_NEEDED : ScrollPane.ScrollBarPolicy.NEVER);
        body.heightProperty().addListener((obs, old, h) -> updateScrollBar.run());
        scroll.viewportBoundsProperty().addListener((obs, old, b) -> updateScrollBar.run());
        VBox.setVgrow(scroll, Priority.ALWAYS);

        footer.getStyleClass().add("modal-footer");
        footer.getChildren().addAll(footerLeft, Ui.spacer(), footerActions);
        footer.setManaged(false);
        footer.setVisible(false);

        getChildren().addAll(top, scroll, footer);
    }

    public ModalDialog body(Node... nodes) {
        body.getChildren().addAll(nodes);
        return this;
    }

    public Button primaryAction(String text, Runnable action) {
        return addAction(Ui.primary(text, null), action);
    }

    public Button dangerAction(String text, Runnable action) {
        return addAction(Ui.button(text, null, "btn-danger"), action);
    }

    public Button secondaryAction(String text, Runnable action) {
        return addAction(Ui.outline(text, null), action);
    }

    /** Adds a "Cancel" button that simply closes the dialog. */
    public Button cancelAction() {
        return addAction(Ui.ghost("Cancel", null), this::close);
    }

    /** Puts a node on the left side of the footer (e.g. a destructive action or a hint). */
    public ModalDialog footerLeft(Node node) {
        footerLeft.getChildren().add(node);
        showFooter();
        return this;
    }

    private Button addAction(Button button, Runnable action) {
        button.setOnAction(e -> action.run());
        footerActions.getChildren().add(button);
        showFooter();
        return button;
    }

    private void showFooter() {
        footer.setManaged(true);
        footer.setVisible(true);
    }

    /** Shows one or more error lines (separated by newlines) at the top of the dialog body. */
    public void showError(String message) {
        VBox lines = Ui.vbox(4);
        for (String line : message.split("\n")) {
            lines.getChildren().add(Ui.wrapping(line));
        }
        HBox box = Ui.hbox(10, Icons.of(Feather.ALERT_CIRCLE, 15, "icon-rose"), Ui.grow(lines));
        box.setAlignment(Pos.TOP_LEFT);
        box.getStyleClass().add("form-error");
        errorBox.getChildren().setAll(box);
        errorBox.setManaged(true);
        errorBox.setVisible(true);
    }

    public void clearError() {
        errorBox.getChildren().clear();
        errorBox.setManaged(false);
        errorBox.setVisible(false);
    }

    public ModalDialog dismissable(boolean dismissable) {
        this.dismissable = dismissable;
        return this;
    }

    public boolean isDismissable() {
        return dismissable;
    }

    public void close() {
        closer.run();
    }

    void onClose(Runnable closer) {
        this.closer = closer;
    }

    /** Ready-made confirmation dialog for destructive or important actions. */
    public static ModalDialog confirm(String title, String message, String confirmText, boolean danger, Runnable onConfirm) {
        ModalDialog dialog = new ModalDialog(title, null, 440);
        dialog.body(Ui.wrapping(message, "text-secondary"));
        dialog.cancelAction();
        Runnable confirm = () -> {
            dialog.close();
            onConfirm.run();
        };
        if (danger) {
            dialog.dangerAction(confirmText, confirm);
        } else {
            dialog.primaryAction(confirmText, confirm);
        }
        return dialog;
    }
}
