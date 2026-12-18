package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.enums.PrescriptionStatus;
import com.careflow.enums.StockStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Prescription;
import com.careflow.patterns.facade.HospitalFacade;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static com.careflow.support.TestHospital.draft;
import static com.careflow.support.TestHospital.line;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PharmacyServiceTest {

    private TestHospital h;

    @BeforeEach
    void setUp() {
        h = new TestHospital();
    }

    /** A completed visit with one prescription line of amoxicillin (10 in stock). */
    private Prescription prescribeAmoxicillin(int quantity) {
        Appointment visit = h.visitInProgress(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        HospitalFacade.CompletedVisit done = ok(h.app.hospital().completeConsultation(visit.getId(),
                draft("Sinusitis", List.of(), line(h.amoxicillin, quantity))));
        h.as("pharmacist");
        return done.prescription();
    }

    private int stock() {
        return h.app.pharmacy().medication(h.amoxicillin.getId()).orElseThrow().getStockQuantity();
    }

    @Test
    void dispensingTheLastUnitsLeavesStockAtZeroAndOutOfStock() {
        Prescription rx = prescribeAmoxicillin(10);

        HospitalFacade.DispenseReceipt receipt = ok(h.app.hospital().dispense(rx.getId(), Map.of(0, 10)));

        assertEquals(0, stock());
        assertEquals(StockStatus.OUT_OF_STOCK, h.app.pharmacy().medication(h.amoxicillin.getId()).orElseThrow().getStockStatus());
        assertEquals(PrescriptionStatus.DISPENSED, receipt.outcome().prescription().getStatus());
        assertEquals("EGP 25.00", com.careflow.common.Money.format(receipt.invoice().getTotal()), "10 x 2.50 billed");
    }

    @Test
    void cannotDispenseMoreThanIsInStock() {
        Prescription rx = prescribeAmoxicillin(12);

        Result<HospitalFacade.DispenseReceipt> result = h.app.hospital().dispense(rx.getId(), Map.of(0, 12));

        assertTrue(result.isFailure());
        assertTrue(result.error().contains("only 10 in stock"), result.error());
        assertEquals(10, stock(), "stock is untouched");
        assertEquals(PrescriptionStatus.PENDING, h.app.consultations().prescription(rx.getId()).orElseThrow().getStatus());
        h.as("accountant");
        assertEquals(1, h.app.billing().all().size(), "only the consultation invoice exists");
    }

    @Test
    void partialDispensingKeepsThePrescriptionOpenUntilEverythingIsGiven() {
        Prescription rx = prescribeAmoxicillin(8);

        ok(h.app.hospital().dispense(rx.getId(), Map.of(0, 3)));
        assertEquals(PrescriptionStatus.PARTIALLY_DISPENSED, h.app.consultations().prescription(rx.getId()).orElseThrow().getStatus());
        assertEquals(7, stock());

        assertTrue(h.app.hospital().dispense(rx.getId(), Map.of(0, 6)).isFailure(), "only 5 are left on the prescription");
        ok(h.app.hospital().dispense(rx.getId(), Map.of(0, 5)));
        assertEquals(PrescriptionStatus.DISPENSED, h.app.consultations().prescription(rx.getId()).orElseThrow().getStatus());
        assertTrue(h.app.hospital().dispense(rx.getId(), Map.of(0, 1)).isFailure(), "a closed prescription cannot be dispensed");
    }

    @Test
    void zeroAndNegativeQuantitiesAreRejected() {
        Prescription rx = prescribeAmoxicillin(5);

        assertTrue(h.app.hospital().dispense(rx.getId(), Map.of(0, 0)).isFailure());
        assertTrue(h.app.hospital().dispense(rx.getId(), Map.of(0, -2)).isFailure());
        assertEquals(10, stock());
    }

    @Test
    void rejectingRequiresAReasonAndClosesThePrescription() {
        Prescription rx = prescribeAmoxicillin(5);

        assertTrue(h.app.pharmacy().reject(rx.getId(), " ").isFailure());
        ok(h.app.pharmacy().reject(rx.getId(), "Interaction with warfarin"));

        assertEquals(PrescriptionStatus.REJECTED, h.app.consultations().prescription(rx.getId()).orElseThrow().getStatus());
        assertTrue(h.app.pharmacy().pending().isEmpty());
    }

    @Test
    void stockStatusFollowsTheReorderThreshold() {
        h.as("pharmacist");
        Prescription rx = prescribeAmoxicillin(7);
        ok(h.app.hospital().dispense(rx.getId(), Map.of(0, 7))); // 3 left, threshold 3

        assertEquals(StockStatus.LOW_STOCK, h.app.pharmacy().medication(h.amoxicillin.getId()).orElseThrow().getStockStatus());
        assertEquals(1, h.app.pharmacy().lowStock().size());

        ok(h.app.pharmacy().restock(h.amoxicillin.getId(), 50));
        assertEquals(StockStatus.IN_STOCK, h.app.pharmacy().medication(h.amoxicillin.getId()).orElseThrow().getStockStatus());
        assertTrue(h.app.pharmacy().restock(h.amoxicillin.getId(), 0).isFailure());
    }

    @Test
    void duplicateMedicationsAreRejected() {
        h.as("pharmacist");

        Result<?> duplicate = h.app.pharmacy().addMedication(new PharmacyService.MedicationDetails("amoxicillin", "capsule",
                "500 mg", 3, new java.math.BigDecimal("3.00")), 5);

        assertTrue(duplicate.isFailure());
    }
}
