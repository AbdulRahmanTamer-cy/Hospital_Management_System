package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.model.Appointment;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.Patient;
import com.careflow.model.WorkingHours;
import com.careflow.service.TimeSlot;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.SearchInput;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Booking and rescheduling: choose patient, department, doctor, date and one of the doctor's free
 * slots. Days the doctor does not work and slots that are taken or already past cannot be chosen.
 */
public final class BookingDialog {

    private static final double DIALOG_WIDTH = 680;

    private final ViewContext ctx;
    private final Appointment rescheduling;
    private final DatePicker date = new DatePicker();
    private final FlowPane slotGrid = new FlowPane(6, 6);
    private final Label hoursInfo = Ui.label("", "field-hint");
    private final ComboBox<Department> department;
    private final ComboBox<Doctor> doctor;
    private final List<Button> slotButtons = new ArrayList<>();
    private Patient patient;
    private LocalTime selectedSlot;

    private BookingDialog(ViewContext ctx, Appointment rescheduling) {
        this.ctx = ctx;
        this.rescheduling = rescheduling;
        List<Department> departments = new ArrayList<>(ctx.app().departments().active());
        department = Forms.combo(departments, Department::getName, "All departments");
        doctor = Forms.combo(ctx.app().doctors().active(), d -> d.getFullName() + "  \u00B7  "
                + ctx.app().departments().nameOf(d.getDepartmentId()), "Choose a doctor");
    }

    /** Opens the booking dialog, optionally with the patient already chosen. */
    public static void book(ViewContext ctx, String patientId) {
        BookingDialog dialog = new BookingDialog(ctx, null);
        if (patientId != null) {
            dialog.patient = ctx.app().patients().find(patientId).orElse(null);
        }
        dialog.show();
    }

    public static void reschedule(ViewContext ctx, Appointment appointment) {
        BookingDialog dialog = new BookingDialog(ctx, appointment);
        dialog.patient = ctx.app().patients().find(appointment.getPatientId()).orElse(null);
        dialog.show();
    }

    private void show() {
        slotGrid.setPrefWrapLength(DIALOG_WIDTH - 44);
        boolean isReschedule = rescheduling != null;
        ModalDialog dialog = new ModalDialog(isReschedule ? "Reschedule appointment" : "New appointment",
                isReschedule ? rescheduling.getId() + " is currently on " + Formats.shortDate(rescheduling.getDate())
                        + " at " + Formats.time(rescheduling.getStartTime()) + "."
                        : "Pick a doctor, a day and one of the free time slots.", DIALOG_WIDTH);

        VBox patientBox = Ui.vbox(6, Ui.label("Patient", "field-label"));
        if (patient != null) {
            patientBox.getChildren().add(patientCard(patient));
        } else {
            patientBox.getChildren().add(patientPicker());
        }

        date.setValue(isReschedule ? rescheduling.getDate() : ctx.today());
        date.setMaxWidth(Double.MAX_VALUE);
        date.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate day, boolean empty) {
                super.updateItem(day, empty);
                Doctor chosen = doctor.getValue();
                boolean closed = chosen != null && chosen.hoursOn(day).isEmpty();
                setDisable(empty || day.isBefore(ctx.today()) || closed);
            }
        });

        department.valueProperty().addListener((obs, old, dep) -> {
            List<Doctor> doctors = dep == null ? ctx.app().doctors().active() : ctx.app().doctors().inDepartment(dep.getId());
            doctor.getItems().setAll(doctors);
            doctor.setValue(null);
        });
        doctor.valueProperty().addListener((obs, old, doc) -> refreshSlots());
        date.valueProperty().addListener((obs, old, day) -> refreshSlots());

        TextField reason = Forms.text("e.g. Follow-up, chest pain", isReschedule ? rescheduling.getReason() : "");

        if (isReschedule) {
            Doctor current = ctx.app().doctors().find(rescheduling.getDoctorId()).orElse(null);
            doctor.setValue(current);
            doctor.setDisable(true);
            department.setDisable(true);
            reason.setDisable(true);
        }
        refreshSlots();

        VBox slotsBox = Ui.vbox(8, Ui.hbox(8, Ui.label("Available times", "field-label"), Ui.spacer(),
                legend("slot", "Free"), legend("slot taken", "Booked"), legend("slot past", "Past")), hoursInfo, slotGrid);

        dialog.body(patientBox,
                Forms.row(Forms.field("Department", department), Forms.field("Doctor", doctor)),
                Forms.field("Date", date),
                slotsBox,
                Forms.field("Reason for visit", reason));
        dialog.cancelAction();
        dialog.primaryAction(isReschedule ? "Move appointment" : "Book appointment", () -> {
            if (patient == null) {
                dialog.showError("Choose a patient.");
                return;
            }
            Doctor chosen = doctor.getValue();
            LocalDate day = Forms.dateValue(date);
            if (isReschedule) {
                ctx.submit(dialog, () -> ctx.app().hospital().rescheduleAppointment(rescheduling.getId(), day, selectedSlot),
                        "Appointment moved", a -> Formats.shortDate(a.getDate()) + " at " + Formats.time(a.getStartTime()),
                        a -> { });
            } else {
                ctx.submit(dialog, () -> ctx.app().hospital().bookAppointment(patient.getId(),
                                chosen == null ? null : chosen.getId(), day, selectedSlot, reason.getText()),
                        "Appointment booked", a -> patient.getFullName() + " with " + chosen.getFullName() + ", "
                                + Formats.shortDate(a.getDate()) + " at " + Formats.time(a.getStartTime()),
                        a -> { });
            }
        });
        ctx.open(dialog);
    }

    private VBox patientPicker() {
        SearchInput search = new SearchInput("Search patient by name, ID or phone", 640);
        search.setMaxWidth(Double.MAX_VALUE);
        ListView<Patient> results = new ListView<>();
        results.setPrefHeight(150);
        results.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Patient p, boolean empty) {
                super.updateItem(p, empty);
                setText(null);
                setGraphic(empty || p == null ? null
                        : Ui.hbox(10, new Avatar(p.getFullName(), 26), Ui.twoLine(p.getFullName(), p.getId() + "  \u00B7  " + p.getPhone())));
            }
        });
        results.getItems().setAll(ctx.app().patients().all().stream().limit(30).toList());
        search.onChange(text -> results.getItems().setAll(ctx.app().patients().search(text).stream().limit(30).toList()));
        results.getSelectionModel().selectedItemProperty().addListener((obs, old, p) -> patient = p);
        VBox box = Ui.vbox(6, search, results);
        box.getStyleClass().add("mini-stat");
        return box;
    }

    private static HBox patientCard(Patient p) {
        HBox card = Ui.hbox(10, new Avatar(p.getFullName(), 32),
                Ui.twoLine(p.getFullName(), p.getId() + "  \u00B7  " + p.getPhone()));
        card.getStyleClass().add("mini-stat");
        return card;
    }

    private static HBox legend(String styleClasses, String text) {
        Label swatch = new Label(" ");
        swatch.getStyleClass().addAll(styleClasses.split(" "));
        swatch.setMinWidth(14);
        swatch.setPrefSize(14, 14);
        swatch.setMaxSize(14, 14);
        swatch.setStyle("-fx-padding: 0; -fx-min-width: 14;");
        return Ui.hbox(5, swatch, Ui.label(text, "text-muted", "text-xs"));
    }

    private void refreshSlots() {
        slotGrid.getChildren().clear();
        slotButtons.clear();
        selectedSlot = null;
        Doctor chosen = doctor.getValue();
        LocalDate day = date.getValue();
        if (chosen == null || day == null) {
            hoursInfo.setText("Choose a doctor and a date to see free times.");
            return;
        }
        String dayName = day.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        Optional<WorkingHours> hours = chosen.hoursOn(day);
        if (hours.isEmpty()) {
            hoursInfo.setText(chosen.getFullName() + " does not work on " + dayName + "s. Working days: " + workingDays(chosen) + ".");
            return;
        }
        List<TimeSlot> slots = ctx.app().appointments().slots(chosen.getId(), day);
        long free = slots.stream().filter(TimeSlot::isBookable).count();
        hoursInfo.setText(dayName + " " + Formats.time(hours.get().start()) + " - " + Formats.time(hours.get().end())
                + "  \u00B7  " + chosen.getSlotMinutes() + " min visits  \u00B7  fee " + Money.format(chosen.getConsultationFee())
                + "  \u00B7  " + free + " of " + slots.size() + " slots free");
        for (TimeSlot slot : slots) {
            boolean own = rescheduling != null && rescheduling.getId().equals(slot.appointmentId());
            Button button = new Button(Formats.time(slot.start()));
            button.getStyleClass().add("slot");
            button.setFocusTraversable(false);
            if (slot.past()) {
                button.getStyleClass().add("past");
            } else if (!slot.isFree() && !own) {
                button.getStyleClass().add("taken");
                Ui.tooltip(button, "Already booked");
            } else {
                button.setOnAction(e -> selectSlot(button, slot.start()));
            }
            slotButtons.add(button);
            slotGrid.getChildren().add(button);
        }
    }

    private void selectSlot(Button button, LocalTime time) {
        slotButtons.forEach(b -> b.getStyleClass().remove("selected"));
        button.getStyleClass().add("selected");
        selectedSlot = time;
    }

    private static String workingDays(Doctor doctor) {
        return String.join(", ", doctor.getSchedule().stream()
                .map(h -> h.day().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)).toList());
    }
}
