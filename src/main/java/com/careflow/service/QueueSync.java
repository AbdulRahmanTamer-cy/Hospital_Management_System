package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.QueueToken;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Startup consistency check between appointments and the waiting queue.
 *
 * <p>While the application runs, {@code HospitalFacade} moves an appointment and its queue
 * token together. Data saved by an older version, or edited by hand, may still disagree, which
 * shows up as checked-in patients missing from the queue screen. This check runs once at startup,
 * before anyone signs in, and repairs such records:</p>
 * <ul>
 *   <li>an active token whose appointment is gone or already finished leaves the queue;</li>
 *   <li>a checked-in or in-progress appointment for today without an active token issued today
 *       gets one ({@code WAITING} or {@code IN_CONSULTATION}), numbered after today's tokens;</li>
 *   <li>a token and its appointment that disagree about whether the consultation has started are
 *       moved forward to the later of the two states.</li>
 * </ul>
 *
 * <p>Like the demo seeder, it writes to the repositories directly: it is data maintenance, not a
 * user action.</p>
 */
public final class QueueSync {

    private QueueSync() {
    }

    /** Repairs the queue and returns how many records were changed. */
    public static int repair(Repository<Appointment> appointments, Repository<QueueToken> tokens, Clock clock) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        int repaired = 0;

        for (QueueToken token : tokens.findWhere(t -> t.getStatus().isActive())) {
            Appointment appointment = appointments.findById(token.getAppointmentId()).orElse(null);
            if (appointment == null || appointment.getStatus().isFinal()) {
                boolean noShow = appointment != null && appointment.getStatus() == AppointmentStatus.NO_SHOW;
                token.finish(noShow ? QueueStatus.NO_SHOW : QueueStatus.DONE, now);
                tokens.save(token);
                repaired++;
            }
        }

        List<Appointment> inClinic = appointments.findWhere(a -> a.getDate().equals(today)
                        && (a.getStatus() == AppointmentStatus.CHECKED_IN || a.getStatus() == AppointmentStatus.IN_PROGRESS))
                .stream()
                .sorted(Comparator.comparing((Appointment a) -> a.getCheckedInAt() == null ? now : a.getCheckedInAt())
                        .thenComparing(Appointment::startsAt))
                .toList();
        for (Appointment appointment : inClinic) {
            List<QueueToken> active = tokens.findWhere(t -> t.getStatus().isActive()
                    && t.getAppointmentId().equals(appointment.getId()));
            Optional<QueueToken> issuedToday = active.stream()
                    .filter(t -> t.getCheckedInAt().toLocalDate().equals(today)).findFirst();
            if (issuedToday.isPresent()) {
                repaired += alignStatus(appointment, issuedToday.get(), appointments, tokens, now);
                continue;
            }
            // tokens issued on another day are invisible in today's queue: replace them
            QueuePriority priority = QueuePriority.NORMAL;
            for (QueueToken stale : active) {
                priority = stale.getPriority();
                stale.finish(QueueStatus.DONE, now);
                tokens.save(stale);
                repaired++;
            }
            tokens.save(issue(appointment, priority, tokens, today, now));
            repaired++;
        }
        return repaired;
    }

    private static QueueToken issue(Appointment appointment, QueuePriority priority, Repository<QueueToken> tokens,
                                    LocalDate today, LocalDateTime now) {
        LocalDateTime arrived = appointment.getCheckedInAt();
        if (arrived == null || arrived.isBefore(today.atStartOfDay())) {
            arrived = today.atStartOfDay(); // e.g. checked in just before midnight
        } else if (arrived.isAfter(now)) {
            arrived = now;
        }
        QueueToken token = new QueueToken(IdGenerator.next("Q-", 1, tokens.ids(), 5),
                QueueService.nextTokenNumber(tokens, today), appointment.getId(), appointment.getPatientId(),
                appointment.getDoctorId(), priority, arrived);
        if (appointment.getStatus() == AppointmentStatus.IN_PROGRESS) {
            token.call(arrived);
            token.beginConsultation();
        }
        return token;
    }

    /** Moves whichever of the two is behind (token or appointment) to the consultation state. */
    private static int alignStatus(Appointment appointment, QueueToken token, Repository<Appointment> appointments,
                                   Repository<QueueToken> tokens, LocalDateTime now) {
        boolean appointmentStarted = appointment.getStatus() == AppointmentStatus.IN_PROGRESS;
        boolean tokenStarted = token.getStatus() == QueueStatus.IN_CONSULTATION;
        if (appointmentStarted && !tokenStarted) {
            if (token.getStatus() != QueueStatus.CALLED) {
                token.call(now);
            }
            token.beginConsultation();
            tokens.save(token);
            return 1;
        }
        if (tokenStarted && !appointmentStarted && appointment.start().isOk()) {
            appointments.save(appointment);
            return 1;
        }
        return 0;
    }
}
