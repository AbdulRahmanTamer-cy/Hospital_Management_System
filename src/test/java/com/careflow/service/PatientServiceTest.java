package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.exception.AccessDeniedException;
import com.careflow.model.Patient;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.careflow.support.TestHospital.details;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientServiceTest {

    private TestHospital h;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
        h.as("reception");
    }

    @Test
    void registersPatientsWithSequentialIds() {
        Patient first = TestHospital.ok(h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));
        Patient second = TestHospital.ok(h.app.patients().register(details("Omar Ali", "+20 10 3333 4444", LocalDate.of(1979, 1, 9))));

        assertEquals("P-1001", first.getId());
        assertEquals("P-1002", second.getId());
        assertEquals(2, h.app.patients().count());
    }

    @Test
    void rejectsInvalidDetailsWithEveryProblemListed() {
        Result<Patient> result = h.app.patients().register(details(" ", "12", TestHospital.TODAY.plusDays(1)));

        assertTrue(result.isFailure());
        assertTrue(result.error().contains("name"), result.error());
        assertTrue(result.error().contains("phone"), result.error());
        assertTrue(result.error().contains("future"), result.error());
        assertEquals(0, h.app.patients().count(), "nothing is saved when validation fails");
    }

    @Test
    void rejectsDuplicatePhoneEvenWhenFormattedDifferently() {
        TestHospital.ok(h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));

        Result<Patient> duplicate = h.app.patients().register(details("Someone Else", "+201011112222", LocalDate.of(1990, 1, 1)));

        assertTrue(duplicate.isFailure());
        assertTrue(duplicate.error().contains("already registered"), duplicate.error());
    }

    @Test
    void rejectsSameNameAndDateOfBirth() {
        TestHospital.ok(h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));

        Result<Patient> duplicate = h.app.patients().register(details("mona hassan", "+20 12 9999 8888", LocalDate.of(1985, 3, 2)));

        assertTrue(duplicate.isFailure());
    }

    @Test
    void searchMatchesNameIdAndPhone() {
        Patient mona = TestHospital.ok(h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));
        TestHospital.ok(h.app.patients().register(details("Omar Ali", "+20 10 3333 4444", LocalDate.of(1979, 1, 9))));

        assertEquals(mona.getId(), h.app.patients().search("mona").get(0).getId());
        assertEquals(mona.getId(), h.app.patients().search("P-1001").get(0).getId());
        assertEquals(mona.getId(), h.app.patients().search("1111 2222").get(0).getId());
        assertEquals(2, h.app.patients().search("").size());
    }

    @Test
    void updateKeepsIdAndRevalidates() {
        Patient mona = TestHospital.ok(h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));

        Patient updated = TestHospital.ok(h.app.patients().update(mona.getId(),
                details("Mona H. Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2), "Penicillin")));
        Result<Patient> invalid = h.app.patients().update(mona.getId(), details("Mona", "abc", LocalDate.of(1985, 3, 2)));

        assertEquals(mona.getId(), updated.getId());
        assertEquals("Mona H. Hassan", h.app.patients().find(mona.getId()).orElseThrow().getFullName());
        assertTrue(invalid.isFailure());
    }

    @Test
    void pharmacistCannotRegisterPatients() {
        h.as("pharmacist");

        assertThrows(AccessDeniedException.class,
                () -> h.app.patients().register(details("Mona Hassan", "+20 10 1111 2222", LocalDate.of(1985, 3, 2))));
    }
}
