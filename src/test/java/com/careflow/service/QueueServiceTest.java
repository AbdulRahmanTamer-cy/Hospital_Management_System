package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Patient;
import com.careflow.model.QueueToken;
import com.careflow.patterns.strategy.ArrivalOrderStrategy;
import com.careflow.patterns.strategy.FairWaitStrategy;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import java.util.List;

import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void anAppointmentCannotBeCheckedInTwice() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        QueueToken first = h.checkIn(appointment, QueuePriority.NORMAL);

        Result<QueueToken> again = h.app.hospital().checkIn(appointment.getId(), QueuePriority.URGENT);

        assertTrue(again.isFailure());
        assertTrue(again.error().contains("already checked in"), again.error());
        assertEquals(List.of(first.getId()), h.app.queue().today().stream().map(QueueToken::getId).toList(),
                "no second token is issued");
    }

    @Test
    void finishedAppointmentsCannotBeCheckedIn() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        ok(h.app.hospital().markNoShow(appointment.getId()));

        Result<QueueToken> late = h.app.hospital().checkIn(appointment.getId(), QueuePriority.NORMAL);

        assertTrue(late.isFailure());
        assertTrue(late.error().contains("Only booked appointments"), late.error());
        assertTrue(h.app.queue().today().isEmpty());
    }

    @Test
    void enqueueRefusesASecondActiveTokenForTheSameAppointment() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        h.checkIn(appointment, QueuePriority.NORMAL);

        Result<QueueToken> duplicate = h.app.queue().enqueue(appointment, QueuePriority.NORMAL);

        assertTrue(duplicate.isFailure(), "the queue itself guards the invariant, not only the facade");
        assertEquals(1, h.app.queue().today().size());
    }

    @Test
    void aPatientCannotHoldTwoActiveQueueTokens() {
        Patient habiba = h.patient("Habiba Nasser");
        Appointment morning = h.book(habiba, LocalTime.of(9, 0));
        Appointment later = h.book(habiba, h.addDoctor("Dr. Karim Mansour"), LocalTime.of(11, 0));
        QueueToken token = h.checkIn(morning, QueuePriority.NORMAL);

        Result<QueueToken> second = h.app.hospital().checkIn(later.getId(), QueuePriority.NORMAL);

        assertTrue(second.isFailure());
        assertTrue(second.error().contains("Habiba Nasser is already in the queue as " + token.getTokenNumber()
                + " for Dr. Hana Said"), second.error());
        assertEquals(AppointmentStatus.BOOKED, h.app.appointments().find(later.getId()).orElseThrow().getStatus(),
                "the refused check-in is rolled back");
        assertEquals(1, h.app.queue().today().size());
        assertTrue(h.app.queue().enqueue(later, QueuePriority.NORMAL).isFailure(),
                "the queue refuses it too when called directly");
    }

    @Test
    void aPatientCanCheckInAgainOnceTheEarlierVisitLeftTheQueue() {
        Patient habiba = h.patient("Habiba Nasser");
        Appointment morning = h.book(habiba, LocalTime.of(9, 0));
        Appointment later = h.book(habiba, h.addDoctor("Dr. Karim Mansour"), LocalTime.of(11, 0));
        h.checkIn(morning, QueuePriority.NORMAL);
        ok(h.app.hospital().cancelAppointment(morning.getId(), "Left"));

        QueueToken token = h.checkIn(later, QueuePriority.NORMAL);

        assertEquals("A-002", token.getTokenNumber(), "numbers keep counting up through the day");
    }

    @Test
    void markingACheckedInPatientAsNoShowTakesThemOutOfTheQueue() {
        Appointment appointment = h.book(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        QueueToken token = h.checkIn(appointment, QueuePriority.NORMAL);

        ok(h.app.hospital().markNoShow(appointment.getId()));

        assertEquals(QueueStatus.NO_SHOW, h.app.queue().find(token.getId()).orElseThrow().getStatus());
        assertFalse(h.app.queue().activeForPatient(appointment.getPatientId()).isPresent());
    }
}
