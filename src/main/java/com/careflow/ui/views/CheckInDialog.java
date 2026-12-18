package com.careflow.ui.views;

import com.careflow.enums.Permission;
import com.careflow.enums.QueuePriority;
import com.careflow.model.Appointment;
import com.careflow.model.Patient;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.SearchInput;
import com.careflow.ui.components.Segmented;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;
import java.util.Locale;

/**
 * Front-desk check-in: picks one of today's booked appointments, sets the triage priority and
 * issues a queue token.
 */
public final class CheckInDialog {

    private CheckInDialog() {
    }

    /** Opens the dialog; {@code preselected} may be null to let the receptionist search. */
    public static void open(ViewContext ctx, Appointment preselected) {
        if (!ctx.can(Permission.MANAGE_QUEUE)) {
            ctx.overlay().error("Not allowed", "Your role cannot check patients in.");
            return;
        }
        ModalDialog dialog = new ModalDialog("Check in patient",
                "Today's booked appointments. The patient gets a queue token for their doctor.", 600);

        Segmented<QueuePriority> priority = new Segmented<>();
        for (QueuePriority p : QueuePriority.values()) {
            priority.add(p.label(), p);
        }
        Label priorityHint = Ui.wrapping("", "text-muted", "text-small");
        priority.onSelect(p -> priorityHint.setText(hint(p)));
        priorityHint.setText(hint(QueuePriority.NORMAL));

        List<Appointment> awaiting = ctx.app().appointments().awaitingCheckIn(ctx.today());
        ListView<Appointment> list = new ListView<>();
        list.setPrefHeight(260);
        list.setPlaceholder(new EmptyState(Feather.CALENDAR, "No one left to check in",
                "Every appointment booked for today has arrived or was cancelled."));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Appointment a, boolean empty) {
                super.updateItem(a, empty);
                setText(null);
                setGraphic(empty || a == null ? null : row(ctx, a));
            }
        });
        list.getItems().setAll(awaiting);

        SearchInput search = new SearchInput("Search by patient name, ID or appointment", 556);
        search.setMaxWidth(Double.MAX_VALUE);
        search.onChange(text -> {
            String q = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            list.getItems().setAll(awaiting.stream().filter(a -> matches(ctx, a, q)).toList());
            if (!list.getItems().isEmpty()) {
                list.getSelectionModel().selectFirst();
            }
        });

        VBox body = Ui.vbox(14);
        if (preselected != null) {
            body.getChildren().add(Ui.vbox(6, Ui.label("Appointment", "field-label"), selectedCard(ctx, preselected)));
        } else {
            body.getChildren().addAll(search, list);
            if (!awaiting.isEmpty()) {
                list.getSelectionModel().selectFirst();
            }
        }
        body.getChildren().add(Ui.vbox(8, Ui.label("Priority", "field-label"), priority, priorityHint));
        dialog.body(body);

        if (ctx.can(Permission.MANAGE_APPOINTMENTS) && preselected == null) {
            Button walkIn = Ui.ghost("Book a walk-in", Feather.PLUS);
            walkIn.setOnAction(e -> {
                dialog.close();
                BookingDialog.book(ctx, null);
            });
            dialog.footerLeft(walkIn);
        }
        dialog.cancelAction();
        dialog.primaryAction("Check in", () -> {
            Appointment chosen = preselected != null ? preselected : list.getSelectionModel().getSelectedItem();
            if (chosen == null) {
                dialog.showError("Choose the appointment of the patient who arrived.");
                return;
            }
            ctx.submit(dialog, () -> ctx.app().hospital().checkIn(chosen.getId(), priority.selected()),
                    "Checked in", token -> patientName(ctx, chosen) + " is token " + token.getTokenNumber()
                            + " for " + ctx.app().doctors().nameOf(chosen.getDoctorId()),
                    token -> { });
        });
        ctx.open(dialog);
    }

    private static String hint(QueuePriority priority) {
        return switch (priority) {
            case NORMAL -> "Seen in turn.";
            case HIGH -> "Moved ahead of normal patients, e.g. elderly, pregnant or in visible pain.";
            case URGENT -> "Seen next by the doctor. Use for patients who should not wait.";
        };
    }

    private static boolean matches(ViewContext ctx, Appointment a, String q) {
        if (q.isEmpty()) {
            return true;
        }
        return a.getId().toLowerCase(Locale.ROOT).contains(q)
                || a.getPatientId().toLowerCase(Locale.ROOT).contains(q)
                || patientName(ctx, a).toLowerCase(Locale.ROOT).contains(q);
    }

    private static HBox row(ViewContext ctx, Appointment a) {
        String name = patientName(ctx, a);
        Label time = Ui.label(Formats.time(a.getStartTime()), "text-medium");
        time.setMinWidth(48);
        HBox row = Ui.hbox(10, time, new Avatar(name, 26),
                Ui.grow(Ui.twoLine(name, a.getPatientId() + "  \u00B7  " + a.getReason())),
                Ui.label(ctx.app().doctors().nameOf(a.getDoctorId()), "text-secondary", "text-small"));
        return row;
    }

    private static HBox selectedCard(ViewContext ctx, Appointment a) {
        String name = patientName(ctx, a);
        HBox card = Ui.hbox(10, new Avatar(name, 32),
                Ui.grow(Ui.twoLine(name, a.getId() + "  \u00B7  " + Formats.time(a.getStartTime()) + " with "
                        + ctx.app().doctors().nameOf(a.getDoctorId()))));
        card.getStyleClass().add("mini-stat");
        return card;
    }

    private static String patientName(ViewContext ctx, Appointment a) {
        return ctx.app().patients().find(a.getPatientId()).map(Patient::getFullName).orElse(a.getPatientId());
    }
}
