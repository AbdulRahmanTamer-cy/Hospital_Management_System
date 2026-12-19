package com.careflow.service;

import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.QueueToken;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static com.careflow.support.TestHospital.TODAY;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The startup check that puts appointments saved by an older version back in step with the queue. */
class QueueSyncTest {

    private static final LocalDateTime LAST_NIGHT = TODAY.minusDays(1).atTime(23, 29);

    private TestHospital h;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
    }

    private int repair() {
        return QueueSync.repair(h.store.appointments, h.store.queueTokens, h.clock);
    }

    private QueueToken tokenFor(Appointment appointment) {
        return h.app.queue().forAppointment(appointment.getId()).orElseThrow();
    }

    /** Stores an appointment as checked in (and optionally started) without going through the facade. */
    private Appointment legacyCheckIn(String patient, LocalTime slot, LocalDateTime arrived, boolean started) {
        Appointment appointment = h.book(h.patient(patient), slot);
        assertTrue(appointment.checkIn(arrived).isOk());
        if (started) {
            assertTrue(appointment.start().isOk());
        }
        h.store.appointments.save(appointment);
        return appointment;
    }

    @Test
    void reissuesTokensForTodaysPatientsWhoWereCheckedInBeforeMidnight() {
        Appointment waiting = legacyCheckIn("Mona Hassan", LocalTime.of(9, 0), LAST_NIGHT, false);
        Appointment withDoctor = legacyCheckIn("Omar Ali", LocalTime.of(9, 30), LAST_NIGHT.plusMinutes(1), true);
        QueueToken staleWaiting = new QueueToken("Q-00001", "A-004", waiting.getId(), waiting.getPatientId(),
                waiting.getDoctorId(), QueuePriority.HIGH, LAST_NIGHT);
        QueueToken staleWithDoctor = new QueueToken("Q-00002", "A-005", withDoctor.getId(), withDoctor.getPatientId(),
                withDoctor.getDoctorId(), QueuePriority.NORMAL, LAST_NIGHT.plusMinutes(1));
        staleWithDoctor.call(LAST_NIGHT.plusMinutes(5));
        staleWithDoctor.beginConsultation();
        h.store.queueTokens.saveAll(List.of(staleWaiting, staleWithDoctor));
        assertTrue(h.app.queue().today().isEmpty(), "the bug: today's queue screen is empty");

        assertEquals(4, repair(), "two stale tokens closed, two tokens issued");

        List<QueueToken> today = h.app.queue().today();
        assertEquals(2, today.size());
        QueueToken reissued = tokenFor(waiting);
        assertEquals(QueueStatus.WAITING, reissued.getStatus());
        assertEquals(QueuePriority.HIGH, reissued.getPriority(), "the triage priority is kept");
        assertEquals(TODAY.atStartOfDay(), reissued.getCheckedInAt());
        assertEquals(QueueStatus.IN_CONSULTATION, tokenFor(withDoctor).getStatus());
        assertEquals(List.of("A-001", "A-002"), today.stream().map(QueueToken::getTokenNumber).toList());
        assertEquals(QueueStatus.DONE, h.store.queueTokens.findById("Q-00001").orElseThrow().getStatus());
        assertEquals(0, repair(), "a second run changes nothing");
    }

    @Test
    void issuesATokenForACheckedInAppointmentThatHasNone() {
        Appointment orphan = legacyCheckIn("Mona Hassan", LocalTime.of(9, 0), h.now().minusMinutes(10), false);
        h.checkIn(h.book(h.patient("Omar Ali"), LocalTime.of(9, 30)), QueuePriority.NORMAL);

        assertEquals(1, repair());

        QueueToken token = tokenFor(orphan);
        assertEquals(QueueStatus.WAITING, token.getStatus());
        assertEquals(orphan.getCheckedInAt(), token.getCheckedInAt(), "the original arrival time is kept");
        assertEquals("A-002", token.getTokenNumber(), "numbered after the tokens already issued today");
    }

    @Test
    void closesActiveTokensOfFinishedAppointments() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        QueueToken token = h.checkIn(appointment, QueuePriority.NORMAL);
        h.as("reception");
        ok(h.app.appointments().markNoShow(appointment.getId())); // bypasses the facade, leaving the token behind

        assertEquals(1, repair());

        assertEquals(QueueStatus.NO_SHOW, h.app.queue().find(token.getId()).orElseThrow().getStatus());
    }

    @Test
    void movesATokenForwardWhenItsAppointmentHasAlreadyStarted() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        QueueToken token = h.checkIn(appointment, QueuePriority.NORMAL);
        Appointment stored = h.app.appointments().find(appointment.getId()).orElseThrow();
        assertTrue(stored.start().isOk());
        h.store.appointments.save(stored);

        assertEquals(1, repair());

        assertEquals(QueueStatus.IN_CONSULTATION, h.app.queue().find(token.getId()).orElseThrow().getStatus());
        assertEquals(AppointmentStatus.IN_PROGRESS, h.app.appointments().find(appointment.getId()).orElseThrow().getStatus());
    }
}
