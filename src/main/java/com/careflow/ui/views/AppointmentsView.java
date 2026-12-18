package com.careflow.ui.views;

import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.Permission;
import com.careflow.model.Appointment;
import com.careflow.model.Doctor;
import com.careflow.model.Patient;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatCard;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Daily and weekly appointment book with filters by doctor and status, and the front-desk
 * actions: check in, reschedule, cancel and mark as no-show.
 */
public final class AppointmentsView extends View {

    private enum Range { DAY, WEEK }

    private enum StatusFilter {
        ALL(Set.of(AppointmentStatus.values())),
        BOOKED(Set.of(AppointmentStatus.BOOKED)),
        IN_CLINIC(Set.of(AppointmentStatus.CHECKED_IN, AppointmentStatus.IN_PROGRESS)),
        COMPLETED(Set.of(AppointmentStatus.COMPLETED)),
        CANCELLED(Set.of(AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW));

        private final Set<AppointmentStatus> statuses;

        StatusFilter(Set<AppointmentStatus> statuses) {
            this.statuses = statuses;
        }
    }

    /** Placeholder entry of the doctor filter meaning "every doctor". */
    private static final Doctor ALL_DOCTORS = new Doctor("", "All doctors", null, null);

    private final DatePicker date = new DatePicker();
    private final Segmented<Range> range = new Segmented<>();
    private final Segmented<StatusFilter> status = new Segmented<>();
    private final Label rangeTitle = Ui.label("", "card-title");
    private final Label rangeSub = Ui.label("", "card-subtitle");
    private final StatCard total = new StatCard("Appointments", Feather.CALENDAR, Tone.BLUE);
    private final StatCard waiting = new StatCard("Still to arrive", Feather.CLOCK, Tone.AMBER);
    private final StatCard done = new StatCard("Completed", Feather.CHECK_CIRCLE, Tone.EMERALD);
    private final StatCard missed = new StatCard("Cancelled & no-show", Feather.X_CIRCLE, Tone.ROSE);
    private ComboBox<Doctor> doctor;
    private DataTable<Appointment> table;

    public AppointmentsView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        List<Doctor> doctors = new ArrayList<>();
        doctors.add(ALL_DOCTORS);
        doctors.addAll(ctx.app().doctors().all());
        doctor = Forms.combo(doctors, Doctor::getFullName, "All doctors");
        doctor.setPrefWidth(200);
        doctor.setValue(ctx.doctorId().flatMap(id -> ctx.app().doctors().find(id)).orElse(ALL_DOCTORS));
        doctor.valueProperty().addListener((obs, old, d) -> refresh());

        date.setValue(ctx.today());
        date.setPrefWidth(150);
        date.valueProperty().addListener((obs, old, d) -> refresh());
        range.add("Day", Range.DAY).add("Week", Range.WEEK).onSelect(r -> refresh());
        status.add("All", StatusFilter.ALL).add("Booked", StatusFilter.BOOKED).add("In clinic", StatusFilter.IN_CLINIC)
                .add("Completed", StatusFilter.COMPLETED).add("Cancelled", StatusFilter.CANCELLED)
                .onSelect(s -> refresh());

        Button previous = Ui.iconButton(Feather.CHEVRON_LEFT, "Previous");
        previous.setOnAction(e -> shift(-1));
        Button next = Ui.iconButton(Feather.CHEVRON_RIGHT, "Next");
        next.setOnAction(e -> shift(1));
        Button today = Ui.outline("Today", null);
        today.setOnAction(e -> date.setValue(ctx.today()));

        Button checkIn = Ui.outline("Check in patient", Feather.LOG_IN);
        checkIn.setOnAction(e -> CheckInDialog.open(ctx, null));
        show(checkIn, ctx.can(Permission.MANAGE_QUEUE));
        Button book = Ui.primary("New appointment", Feather.PLUS);
        book.setOnAction(e -> BookingDialog.book(ctx, null));
        show(book, ctx.can(Permission.MANAGE_APPOINTMENTS));

        Button bookEmpty = Ui.outline("New appointment", Feather.PLUS);
        bookEmpty.setOnAction(book.getOnAction());
        show(bookEmpty, ctx.can(Permission.MANAGE_APPOINTMENTS));
        table = new DataTable<Appointment>(new EmptyState(Feather.CALENDAR, "No appointments",
                "Nothing matches this day and filter.", bookEmpty))
                .node("Time", this::timeCell, 120)
                .node("Patient", this::patientCell, 220)
                .node("Doctor", a -> Ui.twoLine(ctx.app().doctors().nameOf(a.getDoctorId()), departmentOf(a)), 200)
                .text("Reason", Appointment::getReason, 170)
                .node("Status", a -> StatusBadge.of(a.getStatus()), 120)
                .actions(this::actions, 200)
                .maxRows(12)
                .onOpen(a -> ctx.navigator().openPatient(a.getPatientId()));

        HBox stats = Ui.hbox(14, total, waiting, done, missed);
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        HBox toolbar = Ui.hbox(10, previous, today, next, date, range, Ui.spacer(), doctor);

        refreshOn(EventTopic.APPOINTMENTS, EventTopic.QUEUE, EventTopic.PATIENTS, EventTopic.DIRECTORY);
        refreshEvery(Duration.minutes(1));
        refresh();
        return page(
                Ui.pageHeader("Appointments", "Book, check in and manage visits for every doctor.", checkIn, book),
                toolbar,
                stats,
                Ui.flushCard(tableHeader(), table));
    }

    private Node tableHeader() {
        HBox header = Ui.hbox(10, Ui.vbox(3, rangeTitle, rangeSub), Ui.spacer(), status);
        header.getStyleClass().add("card-header");
        return header;
    }

    @Override
    protected void refresh() {
        LocalDate day = date.getValue() == null ? ctx.today() : date.getValue();
        LocalDate from = range.selected() == Range.DAY ? day : day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate to = range.selected() == Range.DAY ? day : from.plusDays(6);
        Doctor selectedDoctor = doctor.getValue();
        boolean anyDoctor = selectedDoctor == null || selectedDoctor == ALL_DOCTORS;

        List<Appointment> inRange = ctx.app().appointments().between(from, to).stream()
                .filter(a -> anyDoctor || a.getDoctorId().equals(selectedDoctor.getId()))
                .sorted(Comparator.comparing(Appointment::startsAt))
                .toList();
        List<Appointment> rows = inRange.stream().filter(a -> status.selected().statuses.contains(a.getStatus())).toList();
        table.setRows(rows);

        long booked = count(inRange, AppointmentStatus.BOOKED);
        long completed = count(inRange, AppointmentStatus.COMPLETED);
        long cancelled = count(inRange, AppointmentStatus.CANCELLED) + count(inRange, AppointmentStatus.NO_SHOW);
        long inClinic = count(inRange, AppointmentStatus.CHECKED_IN) + count(inRange, AppointmentStatus.IN_PROGRESS);
        total.value(String.valueOf(inRange.size())).sub(String.valueOf(inClinic), "in clinic now");
        waiting.value(String.valueOf(booked)).sub(from.equals(to) && from.equals(ctx.today())
                ? "booked, not checked in yet" : "booked");
        done.value(String.valueOf(completed)).sub(Formats.percent(inRange.isEmpty() ? 0 : completed / (double) inRange.size()),
                "of all appointments");
        missed.value(String.valueOf(cancelled)).sub(count(inRange, AppointmentStatus.NO_SHOW) + " no-shows");

        rangeTitle.setText(from.equals(to) ? Formats.longDate(from)
                : Formats.shortDate(from) + "  -  " + Formats.shortDate(to));
        rangeSub.setText(rows.size() + " shown" + (anyDoctor ? " for all doctors" : " for " + selectedDoctor.getFullName())
                + (from.equals(to) && from.equals(ctx.today()) ? "  \u00B7  today" : ""));
    }

    private void shift(int direction) {
        LocalDate day = date.getValue() == null ? ctx.today() : date.getValue();
        date.setValue(day.plusDays((long) direction * (range.selected() == Range.DAY ? 1 : 7)));
    }

    private static long count(List<Appointment> appointments, AppointmentStatus status) {
        return appointments.stream().filter(a -> a.getStatus() == status).count();
    }

    // ---------------------------------------------------------------- cells

    private Node timeCell(Appointment a) {
        String time = Formats.time(a.getStartTime()) + " - " + Formats.time(a.getEndTime());
        if (range.selected() == Range.DAY) {
            return Ui.label(time, "text-medium");
        }
        return Ui.twoLine(Formats.shortDate(a.getDate()), time);
    }

    private Node patientCell(Appointment a) {
        String name = ctx.app().patients().find(a.getPatientId()).map(Patient::getFullName).orElse("Unknown patient");
        return Ui.hbox(10, new Avatar(name), Ui.twoLine(name, a.getPatientId() + "  \u00B7  " + a.getId()));
    }

    private String departmentOf(Appointment a) {
        return ctx.app().doctors().find(a.getDoctorId())
                .map(d -> ctx.app().departments().nameOf(d.getDepartmentId())).orElse("");
    }

    private Node actions(Appointment a) {
        HBox box = Ui.hbox(4);
        boolean booked = a.getStatus() == AppointmentStatus.BOOKED;
        boolean manage = ctx.can(Permission.MANAGE_APPOINTMENTS);
        if (booked && a.getDate().equals(ctx.today()) && ctx.can(Permission.MANAGE_QUEUE)) {
            Button checkIn = Ui.button("Check in", null, "btn-outline", "btn-sm");
            checkIn.setOnAction(e -> CheckInDialog.open(ctx, a));
            box.getChildren().add(checkIn);
        }
        if (booked && manage) {
            Button move = Ui.iconButton(Feather.CALENDAR, "Reschedule");
            move.setOnAction(e -> BookingDialog.reschedule(ctx, a));
            box.getChildren().add(move);
            if (!a.getDate().isAfter(ctx.today())) {
                Button noShow = Ui.iconButton(Feather.USER_X, "Mark as no-show");
                noShow.setOnAction(e -> ctx.open(ModalDialog.confirm("Mark as no-show?",
                        "The appointment " + a.getId() + " will be closed as a no-show. This cannot be undone.",
                        "Mark no-show", true,
                        () -> ctx.perform(() -> ctx.app().appointments().markNoShow(a.getId()),
                                "Marked as no-show", x -> a.getId() + " closed"))));
                box.getChildren().add(noShow);
            }
        }
        if (manage && !a.getStatus().isFinal() && a.getStatus() != AppointmentStatus.IN_PROGRESS) {
            Button cancel = Ui.iconButton(Feather.X_CIRCLE, "Cancel appointment");
            cancel.setOnAction(e -> cancel(a));
            box.getChildren().add(cancel);
        }
        Button file = Ui.iconButton(Feather.FILE_TEXT, "Open patient file");
        file.setOnAction(e -> ctx.navigator().openPatient(a.getPatientId()));
        box.getChildren().add(file);
        return box;
    }

    private void cancel(Appointment a) {
        ModalDialog dialog = new ModalDialog("Cancel appointment",
                a.getId() + " on " + Formats.shortDate(a.getDate()) + " at " + Formats.time(a.getStartTime())
                        + ". The time slot becomes free again.", 460);
        TextField reason = Forms.text("e.g. Patient asked to cancel");
        dialog.body(Forms.field("Reason", reason, "Optional, shown in the patient's history."));
        dialog.secondaryAction("Keep appointment", dialog::close);
        dialog.dangerAction("Cancel appointment", () -> ctx.submit(dialog,
                () -> ctx.app().hospital().cancelAppointment(a.getId(), reason.getText()),
                "Appointment cancelled", x -> a.getId() + " was cancelled", x -> { }));
        ctx.open(dialog);
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
