package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.enums.Permission;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.QueueToken;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.patterns.strategy.QueueOrderingStrategy;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * The waiting queue: issuing tokens, calling the next patient and handling patients who do not
 * answer.
 *
 * <p>The order of the queue comes from the active {@link QueueOrderingStrategy} (Strategy pattern),
 * and every change is published on the {@link EventBus} so queue screens update live
 * (Observer pattern).</p>
 */
public final class QueueService {

    private final Repository<QueueToken> tokens;
    private final AccessGuard access;
    private final EventBus events;
    private final Clock clock;
    private final Supplier<QueueOrderingStrategy> strategy;
    private final Supplier<Integer> maxMissedCalls;

    public QueueService(Repository<QueueToken> tokens, AccessGuard access, EventBus events, Clock clock,
                        Supplier<QueueOrderingStrategy> strategy, Supplier<Integer> maxMissedCalls) {
        this.tokens = tokens;
        this.access = access;
        this.events = events;
        this.clock = clock;
        this.strategy = strategy;
        this.maxMissedCalls = maxMissedCalls;
    }

    /** What happened when a called patient did not answer. */
    public enum MissedCallOutcome { REQUEUED, NO_SHOW }

    public record MissedCall(QueueToken token, MissedCallOutcome outcome) {
    }

    // ---------------------------------------------------------------- changes

    /** Issues a token such as {@code A-014} for a checked-in appointment. */
    public Result<QueueToken> enqueue(Appointment appointment, QueuePriority priority) {
        access.require(Permission.MANAGE_QUEUE);
        if (priority == null) {
            return Result.fail("Choose a priority.");
        }
        Optional<QueueToken> sameAppointment = forAppointment(appointment.getId()).filter(t -> t.getStatus().isActive());
        if (sameAppointment.isPresent()) {
            return Result.fail("This appointment already has queue token " + sameAppointment.get().getTokenNumber()
                    + " (" + sameAppointment.get().getStatus().label().toLowerCase() + ").");
        }
        Optional<QueueToken> samePatient = activeForPatient(appointment.getPatientId());
        if (samePatient.isPresent()) {
            return Result.fail(alreadyQueuedMessage("This patient", samePatient.get(), null));
        }
        LocalDateTime now = LocalDateTime.now(clock);
        String number = nextTokenNumber(tokens, now.toLocalDate());
        String id = IdGenerator.next("Q-", 1, tokens.ids(), 5);
        QueueToken token = new QueueToken(id, number, appointment.getId(), appointment.getPatientId(),
                appointment.getDoctorId(), priority, now);
        tokens.save(token);
        events.publish(EventTopic.QUEUE, "Token " + number + " issued");
        return Result.ok(token);
    }

    /** Calls the patient the strategy puts first in this doctor's queue. */
    public Result<QueueToken> callNext(String doctorId) {
        access.require(Permission.CALL_PATIENTS);
        Optional<QueueToken> busy = active(doctorId).stream()
                .filter(t -> t.getStatus() != QueueStatus.WAITING).findFirst();
        if (busy.isPresent()) {
            QueueToken current = busy.get();
            return Result.fail(current.getStatus() == QueueStatus.CALLED
                    ? current.getTokenNumber() + " has been called already. Start the consultation or mark them as not responding."
                    : "Finish the consultation with " + current.getTokenNumber() + " before calling the next patient.");
        }
        List<QueueToken> waiting = waiting(doctorId);
        if (waiting.isEmpty()) {
            return Result.fail("Nobody is waiting for you right now.");
        }
        QueueToken next = waiting.get(0);
        next.call(LocalDateTime.now(clock));
        tokens.save(next);
        events.publish(EventTopic.QUEUE, "Now calling " + next.getTokenNumber());
        return Result.ok(next);
    }

    /**
     * The called patient did not answer: send them back to the queue, or out of it once they have
     * missed the configured number of calls.
     */
    public Result<MissedCall> markNoResponse(String tokenId) {
        access.require(Permission.CALL_PATIENTS);
        QueueToken token = tokens.findById(tokenId).orElse(null);
        if (token == null || token.getStatus() != QueueStatus.CALLED) {
            return Result.fail("Only a patient who has been called can be marked as not responding.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        token.requeue(now); // counts the missed call
        if (token.getMissedCalls() >= maxMissedCalls.get()) {
            token.finish(QueueStatus.NO_SHOW, now);
            tokens.save(token);
            events.publish(EventTopic.QUEUE, token.getTokenNumber() + " marked as no-show");
            return Result.ok(new MissedCall(token, MissedCallOutcome.NO_SHOW));
        }
        tokens.save(token);
        events.publish(EventTopic.QUEUE, token.getTokenNumber() + " moved back to the queue");
        return Result.ok(new MissedCall(token, MissedCallOutcome.REQUEUED));
    }

    public Result<QueueToken> beginConsultation(String tokenId) {
        access.require(Permission.CONDUCT_CONSULTATION);
        QueueToken token = tokens.findById(tokenId).orElse(null);
        if (token == null || token.getStatus() != QueueStatus.CALLED) {
            return Result.fail("Call the patient before starting the consultation.");
        }
        token.beginConsultation();
        tokens.save(token);
        events.publish(EventTopic.QUEUE, token.getTokenNumber() + " is with the doctor");
        return Result.ok(token);
    }

    /** Takes the token out of the queue once the visit is over (or cancelled). */
    public Result<QueueToken> close(String tokenId, QueueStatus finalStatus) {
        QueueToken token = tokens.findById(tokenId).orElse(null);
        if (token == null) {
            return Result.fail("Queue token not found.");
        }
        token.finish(finalStatus, LocalDateTime.now(clock));
        tokens.save(token);
        events.publish(EventTopic.QUEUE, token.getTokenNumber() + " left the queue");
        return Result.ok(token);
    }

    public Result<QueueToken> changePriority(String tokenId, QueuePriority priority) {
        access.require(Permission.MANAGE_QUEUE);
        QueueToken token = tokens.findById(tokenId).orElse(null);
        if (token == null || token.getStatus() != QueueStatus.WAITING) {
            return Result.fail("Priority can only be changed while the patient is waiting.");
        }
        token.setPriority(priority);
        tokens.save(token);
        events.publish(EventTopic.QUEUE, token.getTokenNumber() + " is now " + priority.label().toLowerCase() + " priority");
        return Result.ok(token);
    }

    /**
     * The next token number of the day ({@code A-001}, {@code A-002}, ...): one past the highest
     * number issued on {@code day}, so numbers stay unique even if earlier tokens were removed.
     */
    static String nextTokenNumber(Repository<QueueToken> tokens, LocalDate day) {
        int highest = tokens.findWhere(t -> t.getCheckedInAt().toLocalDate().equals(day)).stream()
                .mapToInt(t -> tokenSequence(t.getTokenNumber()))
                .max().orElse(0);
        return String.format("A-%03d", highest + 1);
    }

    private static int tokenSequence(String tokenNumber) {
        if (tokenNumber == null || !tokenNumber.startsWith("A-")) {
            return 0;
        }
        try {
            return Integer.parseInt(tokenNumber.substring(2));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- queries

    /** Waiting patients for a doctor (or everyone when {@code doctorId} is null), in call order. */
    public List<QueueToken> waiting(String doctorId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return today().stream()
                .filter(t -> t.getStatus() == QueueStatus.WAITING)
                .filter(t -> doctorId == null || t.getDoctorId().equals(doctorId))
                .sorted(strategy.get().order(now))
                .toList();
    }

    /** Called and in-consultation patients first, then the waiting line in call order. */
    public List<QueueToken> active(String doctorId) {
        List<QueueToken> withDoctor = today().stream()
                .filter(t -> t.getStatus() == QueueStatus.CALLED || t.getStatus() == QueueStatus.IN_CONSULTATION)
                .filter(t -> doctorId == null || t.getDoctorId().equals(doctorId))
                .sorted(Comparator.comparing(QueueToken::getStatus).reversed())
                .toList();
        return Stream.concat(withDoctor.stream(), waiting(doctorId).stream()).toList();
    }

    /** Tokens issued today, oldest first. */
    public List<QueueToken> today() {
        LocalDate today = LocalDate.now(clock);
        return tokens.findWhere(t -> t.getCheckedInAt().toLocalDate().equals(today)).stream()
                .sorted(Comparator.comparing(QueueToken::getCheckedInAt))
                .toList();
    }

    public Optional<QueueToken> find(String tokenId) {
        return tokens.findById(tokenId);
    }

    public Optional<QueueToken> forAppointment(String appointmentId) {
        return tokens.findWhere(t -> appointmentId.equals(t.getAppointmentId())).stream()
                .max(Comparator.comparing(QueueToken::getCheckedInAt));
    }

    /**
     * The token the patient currently holds in today's queue (waiting, called or with a doctor).
     * A patient may hold at most one at a time.
     */
    public Optional<QueueToken> activeForPatient(String patientId) {
        return today().stream()
                .filter(t -> t.getStatus().isActive() && t.getPatientId().equals(patientId))
                .findFirst();
    }

    /**
     * Explains why a patient who already holds {@code token} cannot be checked in again;
     * {@code doctorName} may be null when it is not known.
     */
    public static String alreadyQueuedMessage(String who, QueueToken token, String doctorName) {
        return who + " is already in the queue as " + token.getTokenNumber()
                + (doctorName == null ? "" : " for " + doctorName) + " ("
                + token.getStatus().label().toLowerCase() + "). A patient can hold only one active queue token: "
                + "complete, cancel or mark that visit as a no-show before checking in another appointment.";
    }

    /** Average minutes the currently waiting patients have been waiting. */
    public double averageWaitMinutes() {
        LocalDateTime now = LocalDateTime.now(clock);
        return waiting(null).stream().mapToLong(t -> t.waitedMinutes(now)).average().orElse(0);
    }

    /** Position of the token in its doctor's waiting line, starting at 1, or 0 if not waiting. */
    public int positionOf(QueueToken token) {
        List<QueueToken> line = waiting(token.getDoctorId());
        for (int i = 0; i < line.size(); i++) {
            if (line.get(i).getId().equals(token.getId())) {
                return i + 1;
            }
        }
        return 0;
    }

    public QueueOrderingStrategy currentStrategy() {
        return strategy.get();
    }
}
