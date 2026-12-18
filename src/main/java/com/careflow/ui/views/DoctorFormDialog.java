package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.WorkingHours;
import com.careflow.service.DoctorProfile;
import com.careflow.service.DoctorService;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Add or edit a doctor, including the weekly schedule that limits when they can be booked. */
public final class DoctorFormDialog {

    /** The hospital week starts on Saturday. */
    private static final List<DayOfWeek> WEEK = List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);

    private DoctorFormDialog() {
    }

    public static void open(ViewContext ctx, Doctor existing) {
        boolean editing = existing != null;
        ModalDialog dialog = new ModalDialog(editing ? "Edit " + existing.getFullName() : "Add doctor",
                "Patients can only be booked inside the working hours set here.", 640);

        TextField name = Forms.text("e.g. Dr. Mona Adel", editing ? existing.getFullName() : "");
        TextField specialty = Forms.text("e.g. Interventional cardiology", editing ? existing.getSpecialty() : "");
        List<Department> departments = ctx.app().departments().active();
        ComboBox<Department> department = Forms.combo(departments, Department::getName, "Choose department");
        department.setMaxWidth(Double.MAX_VALUE);
        if (editing) {
            departments.stream().filter(d -> d.getId().equals(existing.getDepartmentId())).findFirst().ifPresent(department::setValue);
        }
        TextField phone = Forms.text("+20 10 1234 5678", editing ? existing.getPhone() : "");
        TextField email = Forms.text("name@careflow.health", editing ? existing.getEmail() : "");
        TextField fee = Forms.decimal("0.00");
        fee.setText(editing ? existing.getConsultationFee().toPlainString() : "");
        ComboBox<Integer> slot = Forms.combo(DoctorService.SLOT_LENGTHS, m -> m + " minutes", "Visit length");
        slot.setMaxWidth(Double.MAX_VALUE);
        slot.setValue(editing ? existing.getSlotMinutes() : 20);

        List<DayRow> rows = new ArrayList<>();
        VBox schedule = Ui.vbox(8, Ui.label("Weekly schedule", "field-label"));
        for (DayOfWeek day : WEEK) {
            Optional<WorkingHours> hours = editing ? existing.hoursOn(day) : Optional.empty();
            DayRow row = new DayRow(day, hours.orElse(null), !editing && day != DayOfWeek.FRIDAY);
            rows.add(row);
            schedule.getChildren().add(row.node);
        }
        schedule.getStyleClass().add("vitals-box");

        dialog.body(Forms.row(Forms.field("Full name *", name), Forms.field("Specialty *", specialty)),
                Forms.row(Forms.field("Department *", department), Forms.field("Visit length *", slot)),
                Forms.row(Forms.field("Phone", phone), Forms.field("Email", email)),
                Forms.field("Consultation fee (" + Money.CURRENCY + ") *", fee),
                schedule);
        dialog.cancelAction();
        dialog.primaryAction(editing ? "Save changes" : "Add doctor", () -> {
            DoctorProfile profile = new DoctorProfile(name.getText(), department.getValue() == null ? null : department.getValue().getId(),
                    specialty.getText(), phone.getText(), email.getText(), Forms.decimalValue(fee),
                    slot.getValue() == null ? 0 : slot.getValue(),
                    rows.stream().map(DayRow::hours).flatMap(Optional::stream).toList());
            if (editing) {
                ctx.submit(dialog, () -> ctx.app().doctors().update(existing.getId(), profile),
                        "Doctor updated", Doctor::getFullName, d -> { });
            } else {
                ctx.submit(dialog, () -> ctx.app().doctors().add(profile),
                        "Doctor added", d -> d.getFullName() + " (" + d.getId() + ") can now be booked. Create a staff account for them under Users.",
                        d -> { });
            }
        });
        ctx.open(dialog);
    }

    /** Times offered in the schedule editor: every half hour. */
    private static List<LocalTime> times() {
        List<LocalTime> times = new ArrayList<>();
        for (int minutes = 6 * 60; minutes <= 23 * 60 + 30; minutes += 30) {
            times.add(LocalTime.of(minutes / 60, minutes % 60));
        }
        return times;
    }

    /** One day of the weekly schedule: a checkbox and a start and end time. */
    private static final class DayRow {
        final DayOfWeek day;
        final CheckBox works;
        final ComboBox<LocalTime> start = Forms.combo(times(), LocalTime::toString, "Start");
        final ComboBox<LocalTime> end = Forms.combo(times(), LocalTime::toString, "End");
        final HBox node;

        DayRow(DayOfWeek day, WorkingHours hours, boolean defaultOn) {
            this.day = day;
            works = new CheckBox(day.getDisplayName(TextStyle.FULL, Locale.ENGLISH));
            works.setMinWidth(130);
            works.setFocusTraversable(false);
            works.setSelected(hours != null || defaultOn);
            start.setValue(hours != null ? hours.start() : LocalTime.of(9, 0));
            end.setValue(hours != null ? hours.end() : LocalTime.of(17, 0));
            start.setPrefWidth(120);
            end.setPrefWidth(120);
            start.disableProperty().bind(works.selectedProperty().not());
            end.disableProperty().bind(works.selectedProperty().not());
            node = Ui.hbox(10, works, start, Ui.label("to", "text-muted", "text-small"), end);
            node.setAlignment(Pos.CENTER_LEFT);
        }

        Optional<WorkingHours> hours() {
            return works.isSelected() ? Optional.of(new WorkingHours(day, start.getValue(), end.getValue())) : Optional.empty();
        }
    }
}
