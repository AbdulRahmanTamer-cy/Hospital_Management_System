package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueuePriority;
import com.careflow.model.Appointment;
import com.careflow.model.Patient;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static com.careflow.support.TestHospital.TODAY;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppointmentServiceTest {

    private TestHospital h;
    private Patient mona;
    private Patient omar;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
        mona = h.patient("Mona Hassan");
        omar = h.patient("Omar Ali");
        h.as("reception");
    }

    private Result<Appointment> book(Patient patient, LocalDate date, LocalTime time) {
        return h.app.hospital().bookAppointment(patient.getId(), h.doctor.getId(), date, time, "Check-up");
    }

    @Test
    void booksAFreeSlotInsideWorkingHours() {
        Appointment appointment = ok(book(mona, TODAY, LocalTime.of(9, 0)));

        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
        assertEquals(LocalTime.of(9, 30), appointment.getEndTime(), "length comes from the doctor's slot size");
    }

    @Test
    void firstAndLastSlotsOfTheDayAreBookable() {
        assertTrue(book(mona, TODAY, LocalTime.of(9, 0)).isOk(), "slot starting exactly at opening time");
        assertTrue(book(omar, TODAY, LocalTime.of(16, 30)).isOk(), "slot ending exactly at closing time");
    }

    @Test
    void rejectsSlotsOutsideWorkingHours() {
        assertTrue(book(mona, TODAY, LocalTime.of(8, 30)).isFailure(), "before opening");
        assertTrue(book(mona, TODAY, LocalTime.of(17, 0)).isFailure(), "starts at closing time");
        assertTrue(book(mona, TODAY, LocalTime.of(16, 45)).isFailure(), "would run past closing time");
        Result<Appointment> saturday = book(mona, LocalDate.of(2026, 12, 19), LocalTime.of(10, 0));
        assertTrue(saturday.isFailure());
        assertTrue(saturday.error().contains("does not work on Saturdays"), saturday.error());
    }

    @Test
    void rejectsTimesBetweenSlotsAndInThePast() {
        assertTrue(book(mona, TODAY, LocalTime.of(9, 10)).isFailure(), "not on the 30-minute grid");
        assertTrue(book(mona, TODAY.minusDays(1), LocalTime.of(10, 0)).isFailure(), "yesterday");
    }

    @Test
    void preventsDoubleBookingUntilTheSlotIsFreedByCancellation() {
        Appointment first = ok(book(mona, TODAY, LocalTime.of(10, 0)));

        Result<Appointment> clash = book(omar, TODAY, LocalTime.of(10, 0));
        assertTrue(clash.isFailure());
        assertTrue(clash.error().contains("already booked"), clash.error());

        ok(h.app.hospital().cancelAppointment(first.getId(), "Patient called"));
        assertTrue(book(omar, TODAY, LocalTime.of(10, 0)).isOk(), "cancelled appointments free their slot");
    }

    @Test
    void patientCannotBeInTwoPlacesAtOnce() {
        ok(book(mona, TODAY, LocalTime.of(10, 0)));

        assertTrue(book(mona, TODAY, LocalTime.of(10, 0)).isFailure());
    }

    @Test
    void rejectsInactiveDoctorAndUnknownPatient() {
        h.as("admin");
        ok(h.app.doctors().setActive(h.doctor.getId(), false));
        h.as("reception");

        assertTrue(book(mona, TODAY, LocalTime.of(10, 0)).error().contains("inactive"));
        Result<Appointment> unknown = h.app.hospital().bookAppointment("P-9999", h.doctor.getId(), TODAY, LocalTime.of(11, 0), "");
        assertTrue(unknown.isFailure());
        assertTrue(unknown.error().contains("P-9999"), unknown.error());
    }

    @Test
    void rescheduleMovesTheAppointmentAndFreesTheOldSlot() {
        Appointment appointment = ok(book(mona, TODAY, LocalTime.of(10, 0)));

        ok(h.app.appointments().reschedule(appointment.getId(), TODAY.plusDays(1), LocalTime.of(14, 0)));

        Appointment moved = h.app.appointments().find(appointment.getId()).orElseThrow();
        assertEquals(TODAY.plusDays(1), moved.getDate());
        assertEquals(LocalTime.of(14, 0), moved.getStartTime());
        assertTrue(book(omar, TODAY, LocalTime.of(10, 0)).isOk());
    }

    @Test
    void completedAppointmentsCannotBeCancelledOrRescheduled() {
        Appointment visit = h.visitInProgress(mona, LocalTime.of(9, 0));
        ok(h.app.hospital().completeConsultation(visit.getId(), TestHospital.draft("Angina", List.of())));
        h.as("reception");

        Result<Appointment> cancel = h.app.hospital().cancelAppointment(visit.getId(), "");
        Result<Appointment> move = h.app.appointments().reschedule(visit.getId(), TODAY.plusDays(1), LocalTime.of(9, 0));

        assertTrue(cancel.isFailure(), "the State pattern refuses cancelling a completed visit");
        assertTrue(move.isFailure());
        assertEquals(AppointmentStatus.COMPLETED, h.app.appointments().find(visit.getId()).orElseThrow().getStatus());
    }

    @Test
    void checkInOnlyOnTheDayOfTheAppointment() {
        Appointment tomorrow = ok(book(mona, TODAY.plusDays(1), LocalTime.of(9, 0)));

        Result<?> early = h.app.hospital().checkIn(tomorrow.getId(), QueuePriority.NORMAL);

        assertTrue(early.isFailure());
        assertEquals(AppointmentStatus.BOOKED, h.app.appointments().find(tomorrow.getId()).orElseThrow().getStatus());
    }

    @Test
    void slotsMarkTakenAndPastTimes() {
        ok(book(mona, TODAY, LocalTime.of(10, 0)));
        h.clock.advance(Duration.ofHours(2)); // 10:00

        List<TimeSlot> slots = h.app.appointments().slots(h.doctor.getId(), TODAY);

        assertEquals(16, slots.size(), "09:00-17:00 in 30-minute slots");
        assertTrue(slots.get(0).past());
        TimeSlot ten = slots.get(2);
        assertFalse(ten.isFree());
        assertTrue(slots.get(3).isBookable());
    }

    @Test
    void rejectsASecondActiveSameDayAppointmentWithTheSameDoctor() {
        Appointment first = ok(book(mona, TODAY, LocalTime.of(10, 0)));

        Result<Appointment> second = book(mona, TODAY, LocalTime.of(14, 0));

        assertTrue(second.isFailure(), "a different, free slot is still a duplicate visit");
        assertTrue(second.error().contains(first.getId()), second.error());
        assertTrue(book(mona, TODAY.plusDays(1), LocalTime.of(14, 0)).isOk(), "another day is fine");
        assertTrue(book(omar, TODAY, LocalTime.of(14, 0)).isOk(), "another patient is fine");
    }

    @Test
    void sameDayDuplicateIsRejectedWhileTheFirstVisitIsCheckedIn() {
        Appointment first = ok(book(mona, TODAY, LocalTime.of(10, 0)));
        h.checkIn(first, QueuePriority.NORMAL);

        assertTrue(book(mona, TODAY, LocalTime.of(14, 0)).isFailure());
    }

    @Test
    void sameDayRebookingIsAllowedOnceTheFirstAppointmentIsCancelled() {
        Appointment first = ok(book(mona, TODAY, LocalTime.of(10, 0)));
        ok(h.app.hospital().cancelAppointment(first.getId(), "Wrong time"));

        assertTrue(book(mona, TODAY, LocalTime.of(14, 0)).isOk());
    }

    @Test
    void rescheduleCannotCreateASameDayDuplicate() {
        ok(book(mona, TODAY, LocalTime.of(10, 0)));
        Appointment tomorrow = ok(book(mona, TODAY.plusDays(1), LocalTime.of(10, 0)));

        Result<Appointment> moved = h.app.hospital().rescheduleAppointment(tomorrow.getId(), TODAY, LocalTime.of(15, 0));

        assertTrue(moved.isFailure(), moved.isOk() ? "" : moved.error());
        assertTrue(h.app.hospital().rescheduleAppointment(tomorrow.getId(), TODAY.plusDays(1), LocalTime.of(15, 0)).isOk(),
                "moving within its own day ignores the appointment itself");
    }
}
