package com.careflow;

import com.careflow.enums.AppointmentStatus;
import com.careflow.model.Appointment;
import com.careflow.repository.DataStore;
import com.careflow.service.DemoDataSeeder;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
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
}
