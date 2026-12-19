package com.careflow;

import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.QueueToken;
import com.careflow.repository.DataStore;
import com.careflow.service.DemoDataSeeder;
import com.careflow.service.QueueSync;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoDataSeederTest {

    private static Clock clockAt(String dateTime) {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(LocalDateTime.parse(dateTime).atZone(zone).toInstant(), zone);
    }

    @Test
    void seedsAliveDataOnlyOnce() {
        DataStore store = DataStore.inMemory();
        Clock clock = clockAt("2026-12-18T11:30");

        assertTrue(DemoDataSeeder.seedIfEmpty(store, clock));
        assertFalse(DemoDataSeeder.seedIfEmpty(store, clock), "second run must not duplicate data");

        AppContext app = new AppContext(store, clock);
        assertTrue(app.auth().login("admin", "admin123").isOk());
        assertEquals(44, app.patients().count());
        assertTrue(app.reports().dashboard().waitingCount() > 0, "today's queue should have waiting patients");
        assertTrue(app.reports().dashboard().revenueThisMonth().signum() > 0);
        assertTrue(app.pharmacy().pending().size() > 0);
        assertTrue(app.pharmacy().lowStock().size() >= 3);
    }

    @Test
    void seededAppointmentsNeverDoubleBookADoctor() {
        DataStore store = DataStore.inMemory();
        DemoDataSeeder.seedIfEmpty(store, clockAt("2026-12-18T23:10"));

        List<Appointment> active = store.appointments.findWhere(a -> a.getStatus() != AppointmentStatus.CANCELLED);
        Set<String> doctorSlots = new HashSet<>();
        for (Appointment a : active) {
            assertTrue(doctorSlots.add(a.getDoctorId() + a.getDate() + a.getStartTime()),
                    "doctor double booked at " + a.getDate() + " " + a.getStartTime());
        }
    }

    /** Includes the times the original bug showed up: seeding just after midnight. */
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-19T00:05", "2026-12-19T02:25", "2026-12-18T08:10", "2026-12-18T11:30",
            "2026-12-16T15:45", "2026-12-20T19:20", "2026-12-18T23:10"})
    void seededPatientsNeverHoldTwoSameDayAppointmentsWithOneDoctorOrOverlappingOnes(String at) {
        DataStore store = DataStore.inMemory();
        DemoDataSeeder.seedIfEmpty(store, clockAt(at));

        Set<String> patientDoctorDay = new HashSet<>();
        Map<String, List<Appointment>> byPatientDay = new HashMap<>();
        for (Appointment a : store.appointments.findAll()) {
            assertTrue(patientDoctorDay.add(a.getPatientId() + "|" + a.getDoctorId() + "|" + a.getDate()),
                    a.getPatientId() + " has two appointments with " + a.getDoctorId() + " on " + a.getDate());
            List<Appointment> sameDay = byPatientDay.computeIfAbsent(a.getPatientId() + "|" + a.getDate(), k -> new ArrayList<>());
            for (Appointment other : sameDay) {
                assertFalse(other.overlaps(a.getDate(), a.getStartTime(), a.getEndTime()),
                        a.getPatientId() + " is booked twice at once: " + other.getId() + " and " + a.getId());
            }
            sameDay.add(a);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-19T00:05", "2026-12-19T02:25", "2026-12-18T08:10", "2026-12-18T11:30",
            "2026-12-16T15:45", "2026-12-20T19:20", "2026-12-18T23:10"})
    void seededCheckedInAndInProgressAppointmentsHaveMatchingQueueTokensOnStartup(String at) {
        Clock clock = clockAt(at);
        DataStore store = DataStore.inMemory();
        DemoDataSeeder.seedIfEmpty(store, clock);
        AppContext app = new AppContext(store, clock);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        List<QueueToken> todaysTokens = app.queue().today();
        for (Appointment a : store.appointments.findAll()) {
            AppointmentStatus status = a.getStatus();
            if (status != AppointmentStatus.CHECKED_IN && status != AppointmentStatus.IN_PROGRESS) {
                continue;
            }
            assertEquals(today, a.getDate(), a.getId() + " is still " + status + " on another day");
            Optional<QueueToken> token = todaysTokens.stream()
                    .filter(t -> t.getAppointmentId().equals(a.getId()) && t.getStatus().isActive()).findFirst();
            assertTrue(token.isPresent(), a.getId() + " is " + status + " but missing from today's queue");
            Set<QueueStatus> expected = status == AppointmentStatus.IN_PROGRESS
                    ? Set.of(QueueStatus.IN_CONSULTATION) : Set.of(QueueStatus.WAITING, QueueStatus.CALLED);
            assertTrue(expected.contains(token.get().getStatus()),
                    a.getId() + " is " + status + " but its token is " + token.get().getStatus());
        }

        for (QueueToken t : store.queueTokens.findAll()) {
            assertEquals(today, t.getCheckedInAt().toLocalDate(), t.getTokenNumber() + " was not issued today");
            assertFalse(t.getCheckedInAt().isAfter(now), t.getTokenNumber() + " checked in in the future");
            Appointment a = store.appointments.findById(t.getAppointmentId()).orElseThrow();
            assertEquals(a.getCheckedInAt(), t.getCheckedInAt(), "token and appointment agree on arrival time");
            if (t.getStatus().isActive()) {
                assertTrue(a.getStatus() == AppointmentStatus.CHECKED_IN || a.getStatus() == AppointmentStatus.IN_PROGRESS,
                        t.getTokenNumber() + " is active but " + a.getId() + " is " + a.getStatus());
            }
        }

        for (int i = 0; i < todaysTokens.size(); i++) {
            assertEquals(String.format("A-%03d", i + 1), todaysTokens.get(i).getTokenNumber(),
                    "tokens are numbered in check-in order");
        }

        assertNoPatientHoldsTwoTokensAtOnce(todaysTokens, now);
        assertEquals(0, QueueSync.repair(store.appointments, store.queueTokens, clock),
                "freshly seeded data needs no repair");
    }

    @Test
    void daytimeSeedHasALiveQueueWithOnePatientInConsultation() {
        Clock clock = clockAt("2026-12-18T11:30");
        DataStore store = DataStore.inMemory();
        DemoDataSeeder.seedIfEmpty(store, clock);

        List<QueueToken> active = store.queueTokens.findWhere(t -> t.getStatus().isActive());
        assertTrue(active.stream().anyMatch(t -> t.getStatus() == QueueStatus.WAITING));
        assertEquals(1, active.stream().filter(t -> t.getStatus() == QueueStatus.IN_CONSULTATION).count());
        assertEquals(1, store.appointments.findWhere(a -> a.getStatus() == AppointmentStatus.IN_PROGRESS).size());
    }

    /** Every token occupies its patient from check-in until it leaves the queue (or now, if still active). */
    private static void assertNoPatientHoldsTwoTokensAtOnce(List<QueueToken> tokens, LocalDateTime now) {
        for (int i = 0; i < tokens.size(); i++) {
            for (int j = i + 1; j < tokens.size(); j++) {
                QueueToken a = tokens.get(i);
                QueueToken b = tokens.get(j);
                if (!a.getPatientId().equals(b.getPatientId())) {
                    continue;
                }
                LocalDateTime aEnd = a.getFinishedAt() == null ? now : a.getFinishedAt();
                LocalDateTime bEnd = b.getFinishedAt() == null ? now : b.getFinishedAt();
                boolean overlap = a.getCheckedInAt().isBefore(bEnd) && b.getCheckedInAt().isBefore(aEnd);
                assertFalse(overlap, a.getPatientId() + " holds " + a.getTokenNumber() + " and "
                        + b.getTokenNumber() + " at the same time");
            }
        }
    }
}
