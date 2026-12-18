package com.careflow.ui.views;

import com.careflow.enums.Permission;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Doctor;
import com.careflow.model.Patient;
import com.careflow.model.QueueToken;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.patterns.strategy.QueueOrderingStrategy;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.StatCard;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Live waiting room. Shows who is with each doctor, the waiting line in the order the configured
 * {@link QueueOrderingStrategy} will call it, and lets the front desk adjust priorities.
 */
public final class QueueView extends View {

    private static final Doctor ALL_DOCTORS = new Doctor("", "All doctors", null, null);
    private static final long LONG_WAIT_MINUTES = 30;

    private final StatCard waitingCard = new StatCard("Waiting now", Feather.USERS, Tone.BLUE);
    private final StatCard waitCard = new StatCard("Average wait", Feather.CLOCK, Tone.AMBER);
    private final StatCard withDoctorsCard = new StatCard("With doctors", Feather.ACTIVITY, Tone.VIOLET);
    private final StatCard seenCard = new StatCard("Seen today", Feather.CHECK_CIRCLE, Tone.EMERALD);
    private final FlowPane serving = new FlowPane(12, 12);
    private final Label strategyLabel = Ui.label("", "chip");
    private final Label lineCount = Ui.label("", "card-subtitle");
    private ComboBox<Doctor> doctor;
    private DataTable<QueueToken> table;

    public QueueView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        List<Doctor> doctors = new ArrayList<>();
        doctors.add(ALL_DOCTORS);
        doctors.addAll(ctx.app().doctors().active());
        doctor = Forms.combo(doctors, Doctor::getFullName, "All doctors");
        doctor.setPrefWidth(200);
        doctor.setValue(ctx.doctorId().flatMap(id -> ctx.app().doctors().find(id)).orElse(ALL_DOCTORS));
        doctor.valueProperty().addListener((obs, old, d) -> refresh());

        List<Node> actions = new ArrayList<>();
        if (ctx.can(Permission.MANAGE_QUEUE)) {
            Button checkIn = Ui.primary("Check in patient", Feather.LOG_IN);
            checkIn.setOnAction(e -> CheckInDialog.open(ctx, null));
            actions.add(checkIn);
        }
        if (ctx.can(Permission.CALL_PATIENTS) && ctx.doctorId().isPresent()) {
            Button call = Ui.primary("Call next patient", Feather.BELL);
            call.setOnAction(e -> Views.callNextPatient(ctx));
            actions.add(call);
        }

        Button checkInEmpty = Ui.outline("Check in patient", Feather.LOG_IN);
        checkInEmpty.setOnAction(e -> CheckInDialog.open(ctx, null));
        checkInEmpty.setVisible(ctx.can(Permission.MANAGE_QUEUE));
        table = new DataTable<QueueToken>(new EmptyState(Feather.COFFEE, "The waiting room is empty",
                "Checked-in patients appear here in the order they will be called.", checkInEmpty))
                .node("Pos.", t -> Ui.label(positionText(t), "text-muted", "text-small"), 44)
                .node("Token", t -> Ui.label(t.getTokenNumber(), "token-cell"), 80)
                .node("Patient", this::patientCell, 230)
                .node("Doctor", t -> Ui.label(ctx.app().doctors().nameOf(t.getDoctorId()), "text-secondary"), 170)
                .node("Priority", t -> StatusBadge.of(t.getPriority()), 100)
                .node("Status", t -> StatusBadge.of(t.getStatus()), 140)
                .node("Waiting", this::waitCell, 130)
                .actions(this::actions, 110)
                .maxRows(14)
                .onOpen(t -> ctx.navigator().openPatient(t.getPatientId()));

        HBox stats = Ui.hbox(14, waitingCard, waitCard, withDoctorsCard, seenCard);
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        QueueOrderingStrategy strategy = ctx.app().queue().currentStrategy();
        Ui.tooltip(strategyLabel, strategy.description());

        VBox servingCard = Ui.card(Ui.cardHeader("Now serving", "Patients called or in consultation right now."), serving);
        HBox listHeader = Ui.hbox(10, Ui.vbox(3, Ui.label("Waiting line", "card-title"), lineCount), Ui.spacer(),
                Icons.of(Feather.SHUFFLE, 14, "icon-muted"), strategyLabel, doctor);
        listHeader.getStyleClass().add("card-header");

        refreshOn(EventTopic.QUEUE, EventTopic.APPOINTMENTS, EventTopic.PATIENTS, EventTopic.SETTINGS);
        refreshEvery(Duration.seconds(30));
        refresh();
        return page(
                Ui.pageHeader("Queue", "Live waiting room. Updates as patients check in and doctors call them.",
                        actions.toArray(Node[]::new)),
                stats,
                servingCard,
                Ui.flushCard(listHeader, table));
    }

    @Override
    protected void refresh() {
        LocalDateTime now = ctx.now();
        Doctor selected = doctor.getValue();
        String doctorId = selected == null || selected == ALL_DOCTORS ? null : selected.getId();

        List<QueueToken> today = ctx.app().queue().today();
        List<QueueToken> active = ctx.app().queue().active(doctorId);
        List<QueueToken> waiting = active.stream().filter(t -> t.getStatus() == QueueStatus.WAITING).toList();
        List<QueueToken> withDoctor = ctx.app().queue().active(null).stream()
                .filter(t -> t.getStatus() != QueueStatus.WAITING).toList();
        table.setRows(active);

        long allWaiting = ctx.app().queue().waiting(null).size();
        long urgent = ctx.app().queue().waiting(null).stream().filter(t -> t.getPriority() != QueuePriority.NORMAL).count();
        waitingCard.value(String.valueOf(allWaiting)).sub(String.valueOf(urgent), "high or urgent priority");
        long longest = ctx.app().queue().waiting(null).stream().mapToLong(t -> t.waitedMinutes(now)).max().orElse(0);
        waitCard.value(Formats.minutes(Math.round(ctx.app().queue().averageWaitMinutes())))
                .sub(Formats.minutes(longest), "longest wait");
        long called = withDoctor.stream().filter(t -> t.getStatus() == QueueStatus.CALLED).count();
        withDoctorsCard.value(String.valueOf(withDoctor.size())).sub(String.valueOf(called), "called, on their way");
        long done = today.stream().filter(t -> t.getStatus() == QueueStatus.DONE).count();
        long noShows = today.stream().filter(t -> t.getStatus() == QueueStatus.NO_SHOW).count();
        seenCard.value(String.valueOf(done)).sub(String.valueOf(noShows), noShows == 1 ? "no-show" : "no-shows");

        strategyLabel.setText(ctx.app().queue().currentStrategy().displayName());
        lineCount.setText(waiting.size() + (waiting.size() == 1 ? " patient" : " patients") + " waiting"
                + (doctorId == null ? "" : " for " + selected.getFullName()));

        serving.getChildren().clear();
        if (withDoctor.isEmpty()) {
            serving.getChildren().add(Ui.label("No patient is with a doctor at the moment.", "text-muted", "text-small"));
        }
        withDoctor.forEach(t -> serving.getChildren().add(servingTile(t, now)));
    }

    // ---------------------------------------------------------------- cells

    private Node servingTile(QueueToken token, LocalDateTime now) {
        boolean called = token.getStatus() == QueueStatus.CALLED;
        Label number = Ui.label(token.getTokenNumber(), "token-big");
        number.setStyle("-fx-font-size: 26px;");
        long minutes = token.getCalledAt() == null ? 0 : java.time.Duration.between(token.getCalledAt(), now).toMinutes();
        VBox text = Ui.vbox(3,
                Ui.label(patientName(token), "text-semibold"),
                Ui.label(ctx.app().doctors().nameOf(token.getDoctorId()), "text-secondary", "text-small"),
                Ui.label((called ? "Called " : "Started ") + Formats.minutes(minutes) + " ago", "text-muted", "text-xs"));
        VBox right = Ui.vbox(6, StatusBadge.of(token.getStatus()));
        right.setAlignment(Pos.TOP_RIGHT);
        number.setMinWidth(Region.USE_PREF_SIZE);
        text.getChildren().forEach(n -> ((Label) n).setMinWidth(Region.USE_PREF_SIZE));
        right.setMinWidth(Region.USE_PREF_SIZE);
        HBox tile = Ui.hbox(16, number, Ui.grow(text), right);
        tile.setAlignment(Pos.CENTER_LEFT);
        tile.getStyleClass().add("now-serving");
        tile.setMinWidth(320);
        return tile;
    }

    private Node patientCell(QueueToken token) {
        String name = patientName(token);
        String sub = token.getPatientId() + (token.getMissedCalls() > 0
                ? "  \u00B7  missed " + token.getMissedCalls() + (token.getMissedCalls() == 1 ? " call" : " calls") : "");
        return Ui.hbox(10, new Avatar(name), Ui.twoLine(name, sub));
    }

    private Node waitCell(QueueToken token) {
        long minutes = token.waitedMinutes(ctx.now());
        boolean longWait = token.getStatus() == QueueStatus.WAITING && minutes >= LONG_WAIT_MINUTES;
        Label label = Ui.label(Formats.minutes(minutes), "text-medium");
        if (longWait) {
            label.getStyleClass().add("text-amber");
        }
        return Ui.vbox(1, label, Ui.label("since " + Formats.time(token.getCheckedInAt().toLocalTime()), "cell-secondary"));
    }

    private String positionText(QueueToken token) {
        if (token.getStatus() != QueueStatus.WAITING) {
            return "-";
        }
        return String.valueOf(ctx.app().queue().positionOf(token));
    }

    private Node actions(QueueToken token) {
        HBox box = Ui.hbox(4);
        if (token.getStatus() == QueueStatus.WAITING && ctx.can(Permission.MANAGE_QUEUE)) {
            Button priority = Ui.iconButton(Feather.FLAG, "Change priority");
            priority.setOnAction(e -> priorityMenu(token).show(priority, Side.BOTTOM, 0, 4));
            Button remove = Ui.iconButton(Feather.X_CIRCLE, "Patient left - cancel visit");
            remove.setOnAction(e -> confirmLeave(token));
            box.getChildren().addAll(priority, remove);
        }
        Button file = Ui.iconButton(Feather.FILE_TEXT, "Open patient file");
        file.setOnAction(e -> ctx.navigator().openPatient(token.getPatientId()));
        box.getChildren().add(file);
        return box;
    }

    private ContextMenu priorityMenu(QueueToken token) {
        ContextMenu menu = new ContextMenu();
        for (QueuePriority p : QueuePriority.values()) {
            MenuItem item = new MenuItem(p.label() + (p == token.getPriority() ? "  (current)" : ""));
            item.setDisable(p == token.getPriority());
            item.setOnAction(e -> ctx.perform(() -> ctx.app().queue().changePriority(token.getId(), p),
                    "Priority changed", t -> t.getTokenNumber() + " is now " + p.label().toLowerCase() + " priority"));
            menu.getItems().add(item);
        }
        return menu;
    }

    private void confirmLeave(QueueToken token) {
        ctx.open(ModalDialog.confirm("Remove " + token.getTokenNumber() + " from the queue?",
                patientName(token) + " will be taken out of the waiting line and the appointment cancelled.",
                "Remove from queue", true,
                () -> ctx.perform(() -> ctx.app().hospital().cancelAppointment(token.getAppointmentId(), "Left before being seen"),
                        "Removed from queue", a -> token.getTokenNumber() + " left the waiting room")));
    }

    private String patientName(QueueToken token) {
        return ctx.app().patients().find(token.getPatientId()).map(Patient::getFullName).orElse(token.getPatientId());
    }
}
