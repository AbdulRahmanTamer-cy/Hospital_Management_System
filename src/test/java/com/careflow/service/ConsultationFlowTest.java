package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.PrescriptionStatus;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Patient;
import com.careflow.model.VitalSigns;
import com.careflow.patterns.facade.HospitalFacade;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import static com.careflow.support.TestHospital.draft;
import static com.careflow.support.TestHospital.line;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The doctor's visit as one transaction through the facade. */
class ConsultationFlowTest {

    private TestHospital h;
    private Patient mona;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
        mona = h.patient("Mona Hassan", "Penicillin");
    }

    @Test
    void completingAVisitRecordsItBillsItAndSendsThePrescriptionToThePharmacy() {
        Appointment visit = h.visitInProgress(mona, LocalTime.of(9, 0));

        HospitalFacade.CompletedVisit done = ok(h.app.hospital().completeConsultation(visit.getId(),
                draft("Acute bronchitis", List.of("Chest X-ray"), line(h.paracetamol, 15))));

        assertEquals(AppointmentStatus.COMPLETED, h.app.appointments().find(visit.getId()).orElseThrow().getStatus());
        assertEquals(QueueStatus.DONE, h.app.queue().forAppointment(visit.getId()).orElseThrow().getStatus());
        assertNotNull(done.prescription());
        assertEquals(PrescriptionStatus.PENDING, done.prescription().getStatus());
        assertEquals(1, h.app.pharmacy().pending().size());
        BigDecimal expected = TestHospital.FEE.add(MedicalTest.byName("Chest X-ray").orElseThrow().price());
        assertEquals(0, expected.compareTo(done.invoice().getTotal()), "consultation fee plus the requested test");
        assertEquals(1, h.app.consultations().historyFor(mona.getId()).size());
    }

    @Test
    void aMissingDiagnosisChangesNothing() {
        Appointment visit = h.visitInProgress(mona, LocalTime.of(9, 0));

        Result<HospitalFacade.CompletedVisit> result = h.app.hospital().completeConsultation(visit.getId(),
                draft("  ", List.of("Chest X-ray"), line(h.paracetamol, 15)));

        assertTrue(result.isFailure());
        assertTrue(result.error().contains("diagnosis"), result.error());
        assertEquals(AppointmentStatus.IN_PROGRESS, h.app.appointments().find(visit.getId()).orElseThrow().getStatus());
        assertEquals(0, h.app.consultations().all().size());
        assertEquals(0, h.app.pharmacy().pending().size());
        h.as("accountant");
        assertEquals(0, h.app.billing().all().size(), "no invoice is issued for a visit that was not recorded");
    }

    @Test
    void prescribingSomethingThePatientIsAllergicToIsBlocked() {
        h.as("pharmacist");
        var penicillin = ok(h.app.pharmacy().addMedication(new PharmacyService.MedicationDetails("Penicillin V", "Tablet",
                "250 mg", 5, new BigDecimal("1.00")), 50));
        Appointment visit = h.visitInProgress(mona, LocalTime.of(9, 0));

        Result<HospitalFacade.CompletedVisit> result = h.app.hospital().completeConsultation(visit.getId(),
                draft("Tonsillitis", List.of(), line(penicillin, 10)));

        assertTrue(result.isFailure());
        assertTrue(result.error().contains("allergic to Penicillin"), result.error());
        assertEquals(AppointmentStatus.IN_PROGRESS, h.app.appointments().find(visit.getId()).orElseThrow().getStatus());
    }

    @Test
    void unrealisticVitalSignsAreRejected() {
        Appointment visit = h.visitInProgress(mona, LocalTime.of(9, 0));
        ConsultationDraft withVitals = new ConsultationDraft("", new VitalSigns("80/120", 400, 47.0, 30),
                "Flu", "", List.of(), List.of(), "");

        Result<HospitalFacade.CompletedVisit> result = h.app.hospital().completeConsultation(visit.getId(), withVitals);

        assertTrue(result.isFailure());
        assertTrue(result.error().contains("Blood pressure"), result.error());
        assertTrue(result.error().contains("Heart rate"), result.error());
        assertTrue(result.error().contains("Temperature"), result.error());
        assertTrue(result.error().contains("Oxygen"), result.error());
    }

    @Test
    void aConsultationMustBeStartedBeforeItCanBeCompleted() {
        Appointment booked = h.book(mona, LocalTime.of(9, 0));
        h.as("dr.hana");

        assertTrue(h.app.hospital().completeConsultation(booked.getId(), draft("Flu", List.of())).isFailure());
    }
}
