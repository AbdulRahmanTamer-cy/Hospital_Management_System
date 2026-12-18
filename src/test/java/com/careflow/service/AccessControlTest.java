package com.careflow.service;

import com.careflow.enums.PaymentMethod;
import com.careflow.enums.Permission;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.Role;
import com.careflow.exception.AccessDeniedException;
import com.careflow.model.Appointment;
import com.careflow.model.Patient;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Map;

import static com.careflow.support.TestHospital.TODAY;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Role-based access control is enforced by the services, not only hidden in the UI. */
class AccessControlTest {

    private TestHospital h;
    private Patient mona;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
        mona = h.patient("Mona Hassan");
    }

    @Test
    void receptionistCannotTreatDispenseOrBill() {
        Appointment appointment = h.book(mona, LocalTime.of(9, 0));
        h.as("reception");

        assertThrows(AccessDeniedException.class, () -> h.app.hospital().callNextPatient(h.doctor.getId()));
        assertThrows(AccessDeniedException.class, () -> h.app.pharmacy().restock(h.amoxicillin.getId(), 5));
        assertThrows(AccessDeniedException.class, () -> h.app.billing().recordPayment("INV-1", BigDecimal.ONE, PaymentMethod.CASH, ""));
        assertTrue(h.app.hospital().checkIn(appointment.getId(), QueuePriority.NORMAL).isOk(), "but can check patients in");
    }

    @Test
    void doctorCannotBookOrManageStaff() {
        h.as("dr.hana");

        assertThrows(AccessDeniedException.class,
                () -> h.app.hospital().bookAppointment(mona.getId(), h.doctor.getId(), TODAY, LocalTime.of(10, 0), ""));
        assertThrows(AccessDeniedException.class, () -> h.app.users().create(Role.RECEPTIONIST, "x.y", "X Y", "secret1", null));
    }

    @Test
    void pharmacistAndAccountantStayInTheirLane() {
        h.as("pharmacist");
        assertThrows(AccessDeniedException.class, () -> h.app.queue().changePriority("Q-00001", QueuePriority.HIGH));

        h.as("accountant");
        assertThrows(AccessDeniedException.class, () -> h.app.hospital().dispense("RX-3001", Map.of(0, 1)));
        assertThrows(AccessDeniedException.class, () -> h.app.settings().update("X", "priority-first", 2));
    }

    @Test
    void administratorCanViewButNotDoClinicalWork() {
        h.as("admin");

        assertTrue(h.app.auth().can(Permission.VIEW_PATIENTS));
        assertFalse(h.app.auth().can(Permission.CONDUCT_CONSULTATION));
        assertThrows(AccessDeniedException.class, () -> h.app.hospital().dispense("RX-3001", Map.of(0, 1)));
    }

    @Test
    void nobodySignedInMeansNoAccess() {
        h.app.auth().logout();

        AccessDeniedException denied = assertThrows(AccessDeniedException.class, () -> h.app.pharmacy().restock(h.amoxicillin.getId(), 5));
        assertTrue(denied.getMessage().contains("System"), denied.getMessage());
    }

    @Test
    void deactivatedAccountsAndWrongPasswordsCannotSignIn() {
        h.as("admin");
        String receptionId = h.app.users().all().stream().filter(u -> u.getUsername().equals("reception"))
                .findFirst().orElseThrow().getId();
        ok(h.app.users().setActive(receptionId, false));
        h.app.auth().logout();

        assertTrue(h.app.auth().login("reception", TestHospital.PASSWORD).error().contains("deactivated"));
        assertEquals("Incorrect username or password.", h.app.auth().login("admin", "wrong-password").error());
        assertEquals("Incorrect username or password.", h.app.auth().login("nobody", "whatever").error(),
                "unknown users get the same message");
    }

    @Test
    void administratorsCannotLockThemselvesOut() {
        h.as("admin");
        String adminId = h.app.auth().currentUser().orElseThrow().getId();

        assertTrue(h.app.users().setActive(adminId, false).isFailure());
    }

    @Test
    void doctorAccountsMustBeLinkedToAnUnclaimedProfile() {
        h.as("admin");

        assertTrue(h.app.users().create(Role.DOCTOR, "dr.ghost", "Dr. Ghost", "secret1", "D-999").isFailure());
        assertTrue(h.app.users().create(Role.DOCTOR, "dr.hana2", "Dr. Hana Said", "secret1", h.doctor.getId()).isFailure(),
                "Dr. Hana already has an account");
        assertTrue(h.app.users().create(Role.RECEPTIONIST, "reception", "Copy", "secret1", null).isFailure(), "username taken");
        assertTrue(h.app.users().create(Role.RECEPTIONIST, "new.desk", "New Desk", "123", null).isFailure(), "password too short");
    }
}
