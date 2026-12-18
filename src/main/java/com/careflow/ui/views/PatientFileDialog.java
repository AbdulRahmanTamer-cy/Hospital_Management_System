package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.Permission;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Invoice;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.model.VitalSigns;
import com.careflow.patterns.facade.HospitalFacade.PatientFile;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * The patient file: demographics plus, depending on the role, visits, appointments,
 * prescriptions and invoices. Medical history is only shown to clinical roles.
 */
public final class PatientFileDialog {

    private enum Tab { OVERVIEW, VISITS, APPOINTMENTS, PRESCRIPTIONS, INVOICES }

    private final ViewContext ctx;
    private final PatientFile file;
    private final StackPane content = new StackPane();

    private PatientFileDialog(ViewContext ctx, PatientFile file) {
        this.ctx = ctx;
        this.file = file;
    }

    public static void open(ViewContext ctx, String patientId) {
        Optional<PatientFile> file = ctx.attempt(() -> ctx.app().hospital().patientFile(patientId).orElse(null));
        if (file.isEmpty()) {
            ctx.overlay().error("Patient not found", "No patient with ID " + patientId + " exists.");
            return;
        }
        new PatientFileDialog(ctx, file.get()).show();
    }

    private void show() {
        Patient p = file.patient();
        ModalDialog dialog = new ModalDialog(p.getFullName(), p.getId() + "  \u00B7  " + p.getAge(ctx.today()) + " years  \u00B7  "
                + p.getGender().label() + "  \u00B7  Blood type " + (p.getBloodType() == null ? "unknown" : p.getBloodType()), 880);

        HBox allergies = Ui.hbox(6);
        if (p.hasAllergies()) {
            allergies.getChildren().add(Ui.label("Allergies", "field-label"));
            p.getAllergies().forEach(a -> allergies.getChildren().add(new StatusBadge(a, Tone.ROSE)));
        } else {
            allergies.getChildren().add(new StatusBadge("No known allergies", Tone.EMERALD));
        }
        HBox identity = Ui.hbox(14, new Avatar(p.getFullName(), 48), Ui.vbox(8, allergies,
                Ui.label("Registered " + Formats.date(p.getRegisteredAt().toLocalDate()), "text-muted", "text-small")));

        Segmented<Tab> tabs = new Segmented<>();
        tabs.add("Overview", Tab.OVERVIEW);
        if (ctx.can(Permission.VIEW_MEDICAL_RECORDS)) {
            tabs.add("Visits (" + file.consultations().size() + ")", Tab.VISITS);
        }
        if (ctx.can(Permission.VIEW_APPOINTMENTS)) {
            tabs.add("Appointments (" + file.appointments().size() + ")", Tab.APPOINTMENTS);
        }
        if (ctx.can(Permission.VIEW_MEDICAL_RECORDS) || ctx.can(Permission.DISPENSE_MEDICATION)) {
            tabs.add("Prescriptions (" + file.prescriptions().size() + ")", Tab.PRESCRIPTIONS);
        }
        if (ctx.can(Permission.VIEW_BILLING)) {
            tabs.add("Invoices (" + file.invoices().size() + ")", Tab.INVOICES);
        }
        tabs.onSelect(this::showTab);
        showTab(Tab.OVERVIEW);
        content.setAlignment(Pos.TOP_LEFT);
        content.setMinHeight(320);

        dialog.body(identity, tabs, content);
        if (ctx.can(Permission.MANAGE_PATIENTS)) {
            Button edit = Ui.outline("Edit details", Feather.EDIT_2);
            edit.setOnAction(e -> {
                dialog.close();
                PatientFormDialog.open(ctx, p, updated -> open(ctx, updated.getId()));
            });
            dialog.footerLeft(edit);
        }
        if (ctx.can(Permission.MANAGE_APPOINTMENTS)) {
            dialog.secondaryAction("Book appointment", () -> {
                dialog.close();
                BookingDialog.book(ctx, p.getId());
            });
        }
        dialog.primaryAction("Done", dialog::close);
        ctx.open(dialog);
    }

    private void showTab(Tab tab) {
        Node node = switch (tab) {
            case OVERVIEW -> overview();
            case VISITS -> visits();
            case APPOINTMENTS -> appointments();
            case PRESCRIPTIONS -> prescriptions();
            case INVOICES -> invoices();
        };
        content.getChildren().setAll(node);
    }

    // ------------------------------------------------------------ overview

    private Node overview() {
        Patient p = file.patient();
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(16);
        info(grid, 0, 0, "Phone", p.getPhone());
        info(grid, 1, 0, "Email", blank(p.getEmail()));
        info(grid, 2, 0, "Date of birth", Formats.date(p.getDateOfBirth()));
        info(grid, 0, 1, "Address", blank(p.getAddress()));
        info(grid, 1, 1, "Emergency contact", blank(p.getEmergencyContactName()));
        info(grid, 2, 1, "Emergency phone", blank(p.getEmergencyContactPhone()));
        for (int i = 0; i < 3; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(33.3);
            grid.getColumnConstraints().add(column);
        }

        long upcoming = file.appointments().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.BOOKED && !a.getDate().isBefore(ctx.today())).count();
        HBox stats = Ui.hbox(10,
                mini("Visits", String.valueOf(file.consultations().size())),
                mini("Upcoming appointments", String.valueOf(upcoming)),
                mini("Last visit", file.consultations().isEmpty() ? "-" : Formats.date(file.consultations().get(0).getCompletedAt().toLocalDate())));
        if (ctx.can(Permission.VIEW_BILLING)) {
            BigDecimal balance = file.invoices().stream().map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
            stats.getChildren().add(mini("Balance due", Money.format(balance)));
        }
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        return Ui.vbox(20, stats, grid);
    }

    private static void info(GridPane grid, int column, int row, String label, String value) {
        grid.add(Ui.vbox(4, Ui.label(label, "field-label"), Ui.wrapping(value)), column, row);
    }

    private static VBox mini(String label, String value) {
        VBox box = Ui.vbox(4, Ui.label(label, "stat-sub"), Ui.label(value, "text-semibold"));
        box.getStyleClass().add("mini-stat");
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    // ------------------------------------------------------------ visits

    private Node visits() {
        if (file.consultations().isEmpty()) {
            return new EmptyState(Feather.ACTIVITY, "No visits yet", "Completed consultations will be listed here.");
        }
        VBox list = Ui.vbox(10);
        for (Consultation c : file.consultations()) {
            VitalSigns v = c.getVitals();
            FlowPane vitals = new FlowPane(6, 6);
            if (!v.isEmpty()) {
                if (v.bloodPressure() != null && !v.bloodPressure().isBlank()) {
                    vitals.getChildren().add(Ui.label("BP " + v.bloodPressure(), "chip"));
                }
                if (v.heartRate() != null) {
                    vitals.getChildren().add(Ui.label("HR " + v.heartRate() + " bpm", "chip"));
                }
                if (v.temperature() != null) {
                    vitals.getChildren().add(Ui.label(v.temperature() + " \u00B0C", "chip"));
                }
                if (v.oxygenSaturation() != null) {
                    vitals.getChildren().add(Ui.label("SpO\u2082 " + v.oxygenSaturation() + "%", "chip"));
                }
            }
            c.getRequestedTests().forEach(t -> vitals.getChildren().add(new StatusBadge(t, Tone.BLUE, false)));

            VBox card = Ui.vbox(8,
                    Ui.hbox(10, Ui.label(c.getDiagnosis(), "text-semibold"), Ui.spacer(),
                            Ui.label(Formats.dateTime(c.getCompletedAt()) + "  \u00B7  " + ctx.app().doctors().nameOf(c.getDoctorId()), "text-muted", "text-small")),
                    Ui.wrapping(blank(c.getSymptoms()), "text-secondary", "text-small"),
                    vitals);
            if (c.getNotes() != null && !c.getNotes().isBlank()) {
                card.getChildren().add(Ui.wrapping("Notes: " + c.getNotes(), "text-muted", "text-small"));
            }
            card.getStyleClass().add("mini-stat");
            list.getChildren().add(card);
        }
        return list;
    }

    // ------------------------------------------------------------ appointments

    private Node appointments() {
        DataTable<Appointment> table = new DataTable<Appointment>(
                new EmptyState(Feather.CALENDAR, "No appointments", "This patient has no appointments yet."))
                .text("Date", a -> Formats.shortDate(a.getDate()) + "  " + Formats.time(a.getStartTime()), 150)
                .node("Doctor", a -> Ui.twoLine(ctx.app().doctors().nameOf(a.getDoctorId()), a.getReason()), 280)
                .node("Status", a -> StatusBadge.of(a.getStatus()), 120)
                .compact()
                .maxRows(8);
        table.setRows(file.appointments());
        return table;
    }

    // ------------------------------------------------------------ prescriptions

    private Node prescriptions() {
        if (file.prescriptions().isEmpty()) {
            return new EmptyState(Feather.FILE_TEXT, "No prescriptions", "Prescriptions written during visits appear here.");
        }
        VBox list = Ui.vbox(10);
        for (Prescription rx : file.prescriptions()) {
            VBox items = Ui.vbox(6);
            for (PrescriptionItem item : rx.getItems()) {
                items.getChildren().add(Ui.hbox(10,
                        Ui.grow(Ui.twoLine(item.getMedicationName(), item.getDosage() + "  \u00B7  " + item.getFrequency() + "  \u00B7  "
                                + item.getDurationDays() + " days  \u00B7  " + item.getInstructions())),
                        Ui.label(item.getDispensedQuantity() + " / " + item.getQuantity() + " dispensed", "text-muted", "text-small")));
            }
            VBox card = Ui.vbox(10,
                    Ui.hbox(10, Ui.label(rx.getId(), "text-semibold"), StatusBadge.of(rx.getStatus()), Ui.spacer(),
                            Ui.label(Formats.dateTime(rx.getCreatedAt()) + "  \u00B7  " + ctx.app().doctors().nameOf(rx.getDoctorId()), "text-muted", "text-small")),
                    items);
            card.getStyleClass().add("mini-stat");
            list.getChildren().add(card);
        }
        return list;
    }

    // ------------------------------------------------------------ invoices

    private Node invoices() {
        DataTable<Invoice> table = new DataTable<Invoice>(
                new EmptyState(Feather.CREDIT_CARD, "No invoices", "Invoices are created when visits are completed."))
                .node("Invoice", i -> Ui.twoLine(i.getId(), i.getTitle()), 260)
                .text("Date", i -> Formats.date(i.getCreatedAt().toLocalDate()), 110)
                .text("Total", i -> Money.format(i.getTotal()), 120)
                .text("Balance", i -> Money.format(i.getBalance()), 120)
                .node("Status", i -> StatusBadge.of(i.getState()), 130)
                .compact()
                .maxRows(8);
        table.setRows(file.invoices());
        return table;
    }
}
