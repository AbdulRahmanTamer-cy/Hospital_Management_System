package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.common.Result;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Doctor;
import com.careflow.model.Patient;
import com.careflow.model.QueueToken;
import com.careflow.patterns.facade.HospitalFacade;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.service.QueueService;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The doctor's workspace: call the next patient, start the consultation once they are in the
 * room (or mark them as not responding), then record the visit. Completing the visit goes
 * through {@link HospitalFacade#completeConsultation}, which saves the consultation and
 * prescription, closes the queue token and bills the patient in one transaction.
 */
public final class ConsultationView extends View {

    private final VBox servingCard = new VBox();
    private final VBox queueCard = new VBox();
    private final VBox workspace = Ui.vbox(16);
    private final Label subtitle = Ui.label("", "page-subtitle");
    private final Button callNext = Ui.primary("Call next patient", Feather.BELL);
    private String shownAppointmentId = "";
    private String doctorId;

    public ConsultationView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        Optional<String> id = ctx.doctorId();
        if (id.isEmpty()) {
            return page(Ui.pageHeader("Consultation", "Only doctors conduct consultations."),
                    Ui.card(new EmptyState(Feather.ACTIVITY, "No doctor profile",
                            "Sign in with a doctor account to see your queue and record visits.")));
        }
        doctorId = id.get();
        callNext.setOnAction(e -> Views.callNextPatient(ctx));

        servingCard.getStyleClass().add("card");
        servingCard.setSpacing(14);
        queueCard.getStyleClass().addAll("card", "card-flush");
        VBox left = Ui.vbox(16, servingCard, queueCard);
        left.setMinWidth(330);
        left.setPrefWidth(330);
        left.setMaxWidth(330);
        HBox.setHgrow(workspace, Priority.ALWAYS);
        HBox columns = Ui.hbox(20, left, workspace);
        columns.setAlignment(Pos.TOP_LEFT);

        VBox titles = Ui.vbox(4, Ui.label("Consultation", "page-title"), subtitle);
        HBox header = Ui.hbox(12, Ui.grow(titles), callNext);
        header.setAlignment(Pos.BOTTOM_LEFT);

        refreshOn(EventTopic.QUEUE, EventTopic.APPOINTMENTS, EventTopic.CLINICAL, EventTopic.PATIENTS);
        refreshEvery(Duration.seconds(30));
        refresh();
        return page(header, columns);
    }

    @Override
    protected void refresh() {
        if (doctorId == null) {
            return;
        }
        LocalDateTime now = ctx.now();
        List<QueueToken> active = ctx.app().queue().active(doctorId);
        List<QueueToken> waiting = active.stream().filter(t -> t.getStatus() == QueueStatus.WAITING).toList();
        Optional<QueueToken> current = active.stream().filter(t -> t.getStatus() != QueueStatus.WAITING).findFirst();

        String doctorName = ctx.app().doctors().nameOf(doctorId);
        subtitle.setText(doctorName + "  \u00B7  " + waiting.size() + (waiting.size() == 1 ? " patient" : " patients")
                + " waiting for you");
        callNext.setDisable(current.isPresent() || waiting.isEmpty());

        renderServing(current, waiting, now);
        renderQueue(waiting, now);

        String appointmentId = current.filter(t -> t.getStatus() == QueueStatus.IN_CONSULTATION)
                .map(QueueToken::getAppointmentId).orElse(null);
        if (!Objects.equals(appointmentId, shownAppointmentId)) {
            shownAppointmentId = appointmentId;
            renderWorkspace(appointmentId, current.orElse(null));
        }
    }

    // ------------------------------------------------------------ left column

    private void renderServing(Optional<QueueToken> current, List<QueueToken> waiting, LocalDateTime now) {
        servingCard.getChildren().clear();
        servingCard.getChildren().add(Ui.label("Now serving", "card-title"));
        if (current.isEmpty()) {
            servingCard.getChildren().add(Ui.wrapping(waiting.isEmpty()
                    ? "Nobody is waiting. New check-ins will appear here automatically."
                    : "Call the next patient when you are ready. They will be called in queue order.", "text-muted", "text-small"));
            Button call = Ui.button("Call next patient", Feather.BELL, "btn-primary", "btn-block");
            call.setOnAction(e -> Views.callNextPatient(ctx));
            call.setDisable(waiting.isEmpty());
            servingCard.getChildren().add(call);
            return;
        }
        QueueToken token = current.get();
        Patient patient = ctx.app().patients().find(token.getPatientId()).orElse(null);
        String name = patient == null ? token.getPatientId() : patient.getFullName();
        long minutes = token.getCalledAt() == null ? 0 : java.time.Duration.between(token.getCalledAt(), now).toMinutes();

        Label number = Ui.label(token.getTokenNumber(), "token-big");
        number.setMinWidth(Region.USE_PREF_SIZE);
        VBox badges = Ui.vbox(6, StatusBadge.of(token.getStatus()), StatusBadge.of(token.getPriority()));
        badges.setAlignment(Pos.CENTER_RIGHT);
        HBox top = Ui.hbox(12, number, Ui.spacer(), badges);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox who = Ui.vbox(3, Ui.label(name, "text-semibold"),
                Ui.label(token.getPatientId() + (token.getMissedCalls() > 0 ? "  \u00B7  missed " + token.getMissedCalls() + " call(s)" : ""),
                        "text-muted", "text-small"),
                Ui.label((token.getStatus() == QueueStatus.CALLED ? "Called " : "In the room for ") + Formats.minutes(minutes)
                        + (token.getStatus() == QueueStatus.CALLED ? " ago" : ""), "text-muted", "text-xs"));
        VBox box = Ui.vbox(12, top, Ui.hbox(10, new Avatar(name, 34), who));
        box.getStyleClass().add("now-serving");
        servingCard.getChildren().add(box);

        if (token.getStatus() == QueueStatus.CALLED) {
            Button start = Ui.button("Start consultation", Feather.PLAY, "btn-primary", "btn-block");
            start.setOnAction(e -> ctx.perform(() -> ctx.app().hospital().startConsultation(token.getId()),
                    "Consultation started", a -> name + " is with you now"));
            Button missed = Ui.button("Patient not responding", Feather.USER_X, "btn-outline", "btn-block");
            missed.setOnAction(e -> notResponding(token, name));
            int max = ctx.app().settings().current().getMaxMissedCalls();
            servingCard.getChildren().addAll(start, missed, Ui.wrapping("After " + max
                    + " missed calls the patient is marked as a no-show.", "text-muted", "text-xs"));
        }
    }

    private void notResponding(QueueToken token, String name) {
        ctx.attempt(() -> ctx.app().hospital().patientDidNotRespond(token.getId())).ifPresent(result -> {
            if (result.isFailure()) {
                ctx.overlay().error("Action not completed", result.error());
            } else if (result.value().outcome() == QueueService.MissedCallOutcome.NO_SHOW) {
                ctx.overlay().success("Marked as no-show", name + " missed " + result.value().token().getMissedCalls()
                        + " calls and was removed from the queue.");
            } else {
                ctx.overlay().success("Moved back to the queue", name + " can be called again later.");
            }
        });
    }

    private void renderQueue(List<QueueToken> waiting, LocalDateTime now) {
        queueCard.getChildren().setAll(Ui.cardHeader("Your queue",
                "Order set by " + ctx.app().queue().currentStrategy().displayName().toLowerCase()));
        if (waiting.isEmpty()) {
            Label none = Ui.label("No one is waiting.", "text-muted", "text-small");
            VBox pad = Ui.vbox(0, none);
            pad.setStyle("-fx-padding: 4 18 18 18;");
            queueCard.getChildren().add(pad);
            return;
        }
        int shown = Math.min(waiting.size(), 8);
        for (int i = 0; i < shown; i++) {
            QueueToken t = waiting.get(i);
            String name = ctx.app().patients().find(t.getPatientId()).map(Patient::getFullName).orElse(t.getPatientId());
            Label token = Ui.label(t.getTokenNumber(), "token-cell");
            token.setMinWidth(50);
            VBox text = Ui.twoLine(name, "Waiting " + Formats.minutes(t.waitedMinutes(now)));
            HBox row = Ui.hbox(10, token, Ui.grow(text), StatusBadge.of(t.getPriority()));
            row.getStyleClass().add("list-row");
            if (i == shown - 1) {
                row.getStyleClass().add("last");
            }
            queueCard.getChildren().add(row);
        }
        if (waiting.size() > shown) {
            Label more = Ui.label("+" + (waiting.size() - shown) + " more", "text-muted", "text-small");
            VBox pad = Ui.vbox(0, more);
            pad.setStyle("-fx-padding: 10 18 14 18;");
            queueCard.getChildren().add(pad);
        }
    }

    // ------------------------------------------------------------ workspace

    private void renderWorkspace(String appointmentId, QueueToken token) {
        workspace.getChildren().clear();
        Appointment appointment = appointmentId == null ? null : ctx.app().appointments().find(appointmentId).orElse(null);
        Patient patient = appointment == null ? null : ctx.app().patients().find(appointment.getPatientId()).orElse(null);
        if (appointment == null || patient == null) {
            String message = token != null && token.getStatus() == QueueStatus.CALLED
                    ? "Start the consultation once " + ctx.app().patients().find(token.getPatientId())
                    .map(Patient::getFullName).orElse("the patient") + " is in the room."
                    : "Call the next patient from your queue to begin.";
            workspace.getChildren().add(Ui.card(new EmptyState(Feather.CLIPBOARD, "No consultation in progress", message)));
            return;
        }

        workspace.getChildren().add(patientCard(patient, appointment));
        if (patient.hasAllergies()) {
            workspace.getChildren().add(new AlertBanner(Tone.ROSE, Feather.ALERT_TRIANGLE,
                    "Allergies: " + String.join(", ", patient.getAllergies()),
                    "Prescriptions that clash with these allergies are blocked."));
        }
        workspace.getChildren().add(historyCard(patient));

        ConsultationForm form = new ConsultationForm(ctx.app().pharmacy().inventory());
        VBox errors = Ui.vbox(0);
        Doctor doctor = ctx.app().doctors().find(appointment.getDoctorId()).orElse(null);
        Button complete = Ui.primary("Complete consultation", Feather.CHECK);
        complete.setOnAction(e -> complete(appointment, patient, form, errors));
        Label billing = Ui.label(doctor == null ? "" : "Consultation fee " + Money.format(doctor.getConsultationFee())
                + " plus requested tests is billed automatically.", "text-muted", "text-small");
        HBox footer = Ui.hbox(12, billing, Ui.spacer(), complete);
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox formCard = Ui.card(Ui.cardHeader("Visit record", "Started " + Formats.time(ctx.now().toLocalTime().withSecond(0).withNano(0))
                + "  \u00B7  " + appointment.getReason()), errors, form.build(), Ui.divider(), footer);
        workspace.getChildren().add(formCard);
    }

    private Node patientCard(Patient patient, Appointment appointment) {
        String facts = patient.getId() + "  \u00B7  " + patient.getAge(ctx.today()) + " years  \u00B7  "
                + patient.getGender().label() + (patient.getBloodType() == null ? "" : "  \u00B7  Blood " + patient.getBloodType());
        Button file = Ui.outline("Patient file", Feather.FILE_TEXT);
        file.getStyleClass().add("btn-sm");
        file.setOnAction(e -> ctx.navigator().openPatient(patient.getId()));
        HBox card = Ui.hbox(14, new Avatar(patient.getFullName(), 44),
                Ui.grow(Ui.vbox(4, Ui.label(patient.getFullName(), "card-title"), Ui.label(facts, "text-secondary", "text-small"),
                        Ui.label(appointment.getId() + "  \u00B7  booked " + Formats.time(appointment.getStartTime()),
                                "text-muted", "text-xs"))),
                file);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("card");
        return card;
    }

    private Node historyCard(Patient patient) {
        List<Consultation> history = ctx.app().consultations().historyFor(patient.getId());
        VBox card = Ui.flushCard(Ui.cardHeader("Previous visits", history.isEmpty() ? "First visit to the hospital."
                : history.size() + " recorded consultation" + (history.size() == 1 ? "" : "s")));
        int shown = Math.min(history.size(), 3);
        for (int i = 0; i < shown; i++) {
            Consultation c = history.get(i);
            HBox row = Ui.hbox(12, Icons.of(Feather.FILE_TEXT, 15, "icon-muted"),
                    Ui.grow(Ui.twoLine(c.getDiagnosis(), ctx.app().doctors().nameOf(c.getDoctorId())
                            + (c.getVitals().isEmpty() ? "" : "  \u00B7  " + vitalsSummary(c)))),
                    Ui.label(Formats.date(c.getCompletedAt().toLocalDate()), "text-muted", "text-small"));
            row.getStyleClass().add("list-row");
            if (i == shown - 1) {
                row.getStyleClass().add("last");
            }
            card.getChildren().add(row);
        }
        return card;
    }

    private static String vitalsSummary(Consultation c) {
        StringBuilder text = new StringBuilder();
        if (c.getVitals().bloodPressure() != null) {
            text.append("BP ").append(c.getVitals().bloodPressure());
        }
        if (c.getVitals().heartRate() != null) {
            text.append(text.isEmpty() ? "" : ", ").append("HR ").append(c.getVitals().heartRate());
        }
        if (c.getVitals().temperature() != null) {
            text.append(text.isEmpty() ? "" : ", ").append(c.getVitals().temperature()).append(" \u00B0C");
        }
        return text.toString();
    }

    private void complete(Appointment appointment, Patient patient, ConsultationForm form, VBox errors) {
        Optional<Result<HospitalFacade.CompletedVisit>> outcome =
                ctx.attempt(() -> ctx.app().hospital().completeConsultation(appointment.getId(), form.draft()));
        if (outcome.isEmpty()) {
            return;
        }
        Result<HospitalFacade.CompletedVisit> result = outcome.get();
        if (result.isFailure()) {
            VBox lines = Ui.vbox(4);
            for (String line : result.error().split("\n")) {
                lines.getChildren().add(Ui.wrapping(line));
            }
            HBox box = Ui.hbox(10, Icons.of(Feather.ALERT_CIRCLE, 15, "icon-rose"), Ui.grow(lines));
            box.setAlignment(Pos.TOP_LEFT);
            box.getStyleClass().add("form-error");
            errors.getChildren().setAll(box);
            return;
        }
        HospitalFacade.CompletedVisit visit = result.value();
        String message = "Invoice " + visit.invoice().getId() + " issued for " + Money.format(visit.invoice().getTotal())
                + (visit.prescription() == null ? "." : ". Prescription " + visit.prescription().getId() + " sent to the pharmacy.");
        ctx.overlay().success("Visit with " + patient.getFullName() + " completed", message);
        shownAppointmentId = "";
        requestRefresh();
    }
}
