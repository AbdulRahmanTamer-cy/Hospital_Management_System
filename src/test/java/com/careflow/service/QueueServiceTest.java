package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.QueueToken;
import com.careflow.patterns.strategy.ArrivalOrderStrategy;
import com.careflow.patterns.strategy.FairWaitStrategy;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;

import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueueServiceTest {

    private TestHospital h;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
    }

    private QueueToken arrive(String name, LocalTime slot, QueuePriority priority) {
        Appointment appointment = h.book(h.patient(name), slot);
        return h.checkIn(appointment, priority);
    }

    private QueueToken callNext() {
        h.as("dr.hana");
        return ok(h.app.hospital().callNextPatient(h.doctor.getId()));
    }

    private void useStrategy(String key) {
        h.as("admin");
        ok(h.app.settings().update("Test Hospital", key, 2));
    }

    @Test
    void tokensAreNumberedInArrivalOrder() {
        assertEquals("A-001", arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL).getTokenNumber());
        assertEquals("A-002", arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.NORMAL).getTokenNumber());
    }

    @Test
    void priorityFirstCallsUrgentPatientsBeforeEarlierArrivals() {
        arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        h.clock.advance(Duration.ofMinutes(5));
        QueueToken urgent = arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.URGENT);

        assertEquals(urgent.getId(), callNext().getId());
    }

    @Test
    void arrivalOrderIgnoresHighPriority() {
        useStrategy(ArrivalOrderStrategy.KEY);
        QueueToken first = arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        h.clock.advance(Duration.ofMinutes(5));
        arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.HIGH);

        assertEquals(first.getId(), callNext().getId());
    }

    @Test
    void fairWaitLetsALongWaitingNormalPatientOvertakeANewHighPriorityOne() {
        useStrategy(FairWaitStrategy.KEY);
        QueueToken patient = arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        h.clock.advance(Duration.ofMinutes(70));
        arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.HIGH);

        assertEquals(patient.getId(), callNext().getId());
    }

    @Test
    void doctorCannotCallTheNextPatientWhileOneIsCalled() {
        arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.NORMAL);
        callNext();

        Result<QueueToken> again = h.app.hospital().callNextPatient(h.doctor.getId());

        assertTrue(again.isFailure());
        assertTrue(again.error().contains("called already"), again.error());
    }

    @Test
    void callingAnEmptyQueueIsAFailureNotAnError() {
        h.as("dr.hana");

        assertTrue(h.app.hospital().callNextPatient(h.doctor.getId()).isFailure());
    }

    @Test
    void missedCallRequeuesThenMarksNoShowAtTheLimit() {
        QueueToken token = arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        callNext();

        QueueService.MissedCall first = ok(h.app.hospital().patientDidNotRespond(token.getId()));
        assertEquals(QueueService.MissedCallOutcome.REQUEUED, first.outcome());
        assertEquals(QueueStatus.WAITING, h.app.queue().find(token.getId()).orElseThrow().getStatus());

        callNext();
        QueueService.MissedCall second = ok(h.app.hospital().patientDidNotRespond(token.getId()));
        assertEquals(QueueService.MissedCallOutcome.NO_SHOW, second.outcome(), "the default limit is two missed calls");
        assertEquals(QueueStatus.NO_SHOW, h.app.queue().find(token.getId()).orElseThrow().getStatus());
        assertEquals(AppointmentStatus.NO_SHOW,
                h.app.appointments().find(token.getAppointmentId()).orElseThrow().getStatus());
    }

    @Test
    void priorityCanOnlyChangeWhileWaiting() {
        QueueToken token = arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);

        ok(h.app.queue().changePriority(token.getId(), QueuePriority.HIGH));
        callNext();
        h.as("reception");

        assertTrue(h.app.queue().changePriority(token.getId(), QueuePriority.URGENT).isFailure());
    }

    @Test
    void averageWaitCountsOnlyWaitingPatients() {
        arrive("Mona Hassan", LocalTime.of(9, 0), QueuePriority.NORMAL);
        h.clock.advance(Duration.ofMinutes(20));
        arrive("Omar Ali", LocalTime.of(9, 30), QueuePriority.NORMAL);

        assertEquals(10.0, h.app.queue().averageWaitMinutes(), 0.001);
    }
}
