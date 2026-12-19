package com.careflow.support;

import com.careflow.AppContext;
import com.careflow.common.Result;
import com.careflow.enums.Gender;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.Role;
import com.careflow.model.Appointment;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.PatientDetails;
import com.careflow.model.QueueToken;
import com.careflow.model.User;
import com.careflow.model.WorkingHours;
import com.careflow.patterns.factory.UserFactory;
import com.careflow.repository.DataStore;
import com.careflow.service.ConsultationDraft;
import com.careflow.service.DoctorProfile;
import com.careflow.service.PasswordHasher;
import com.careflow.service.PharmacyService;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * A small, predictable hospital for tests, built through the real services: one department,
 * one doctor working Sunday to Thursday 09:00-17:00 in 30-minute slots, two medications and an
 * account for every role (password {@value #PASSWORD}). The clock starts on Wednesday
 * 16 December 2026 at 08:00.
 */
public final class TestHospital {

    public static final String PASSWORD = "secret1";
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    public static final BigDecimal FEE = new BigDecimal("300.00");

    public final MutableClock clock = new MutableClock(TODAY.atTime(8, 0));
    public final DataStore store;
    public final AppContext app;
    public final Department department;
    public final Doctor doctor;
    public final Medication amoxicillin;
    public final Medication paracetamol;
    private int phoneCounter = 1000;

    public TestHospital() {
        this(DataStore.inMemory());
    }

    public TestHospital(DataStore store) {
        this.store = store;
        app = new AppContext(store, clock);

        PasswordHasher hasher = new PasswordHasher();
        User admin = UserFactory.create(Role.ADMINISTRATOR, "U-001", "admin", "Ada Admin", null);
        PasswordHasher.Hashed hashed = hasher.hash(PASSWORD);
        admin.setPassword(hashed.hash(), hashed.salt());
        store.users.save(admin);

        as("admin");
        department = ok(app.departments().add("Cardiology", "Heart and vessels"));
        List<WorkingHours> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY)) {
            week.add(new WorkingHours(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        doctor = ok(app.doctors().add(new DoctorProfile("Dr. Hana Said", department.getId(), "Cardiology",
                "+20 10 0000 0001", "hana@test.health", FEE, 30, week)));
        ok(app.users().create(Role.RECEPTIONIST, "reception", "Rami Desk", PASSWORD, null));
        ok(app.users().create(Role.DOCTOR, "dr.hana", "Dr. Hana Said", PASSWORD, doctor.getId()));
        ok(app.users().create(Role.PHARMACIST, "pharmacist", "Pia Pharm", PASSWORD, null));
        ok(app.users().create(Role.ACCOUNTANT, "accountant", "Aya Count", PASSWORD, null));

        as("pharmacist");
        amoxicillin = ok(app.pharmacy().addMedication(new PharmacyService.MedicationDetails("Amoxicillin", "Capsule",
                "500 mg", 3, new BigDecimal("2.50")), 10));
        paracetamol = ok(app.pharmacy().addMedication(new PharmacyService.MedicationDetails("Paracetamol", "Tablet",
                "500 mg", 20, new BigDecimal("0.50")), 100));
        app.auth().logout();
    }

    /** Signs in as the given user (logging out whoever was signed in). */
    public TestHospital as(String username) {
        app.auth().logout();
        ok(app.auth().login(username, PASSWORD));
        return this;
    }

    public static <T> T ok(Result<T> result) {
        if (result.isFailure()) {
            fail("Expected success but got: " + result.error());
        }
        return result.value();
    }

    public static PatientDetails details(String name, String phone, LocalDate birth, String... allergies) {
        return new PatientDetails(name, phone, "", "1 Nile St, Cairo", birth, Gender.FEMALE, "O+",
                List.of(allergies), "", "");
    }

    /** Registers a patient with a unique phone number. */
    public Patient patient(String name, String... allergies) {
        as("reception");
        return ok(app.patients().register(details(name, "+20 11 555 " + (phoneCounter++), LocalDate.of(1990, 5, 1), allergies)));
    }

    public Appointment book(Patient patient, LocalTime time) {
        return book(patient, doctor, time);
    }

    public Appointment book(Patient patient, Doctor withDoctor, LocalTime time) {
        as("reception");
        return ok(app.hospital().bookAppointment(patient.getId(), withDoctor.getId(), TODAY, time, "Check-up"));
    }

    /** Adds another doctor to the same department, working the same hours as {@link #doctor}. */
    public Doctor addDoctor(String name) {
        as("admin");
        return ok(app.doctors().add(new DoctorProfile(name, department.getId(), "Cardiology",
                "+20 10 0000 " + (phoneCounter++), name.replaceAll("\\W", "").toLowerCase() + "@test.health", FEE, 30,
                doctor.getSchedule())));
    }

    public QueueToken checkIn(Appointment appointment, QueuePriority priority) {
        as("reception");
        return ok(app.hospital().checkIn(appointment.getId(), priority));
    }

    /** Books, checks in, calls and starts a visit for the patient; returns the appointment. */
    public Appointment visitInProgress(Patient patient, LocalTime time) {
        Appointment appointment = book(patient, time);
        checkIn(appointment, QueuePriority.NORMAL);
        as("dr.hana");
        QueueToken called = ok(app.hospital().callNextPatient(doctor.getId()));
        assertTrue(called.getAppointmentId().equals(appointment.getId()), "the only waiting patient is called");
        ok(app.hospital().startConsultation(called.getId()));
        return appointment;
    }

    public static ConsultationDraft draft(String diagnosis, List<String> tests, ConsultationDraft.PrescriptionLine... lines) {
        return new ConsultationDraft("Chest pain", null, diagnosis, "", tests, List.of(lines), "");
    }

    public static ConsultationDraft.PrescriptionLine line(Medication medication, int quantity) {
        return new ConsultationDraft.PrescriptionLine(medication.getId(), "1 tablet", "3 times daily", 5, quantity, "");
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
