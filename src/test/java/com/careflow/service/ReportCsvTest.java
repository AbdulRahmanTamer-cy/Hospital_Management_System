package com.careflow.service;

import com.careflow.support.TestHospital;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static com.careflow.support.TestHospital.TODAY;
import static com.careflow.support.TestHospital.draft;
import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportCsvTest {

    @Test
    void escapesCellsThatWouldBreakTheFormat() {
        assertEquals("plain", ReportCsv.escape("plain"));
        assertEquals("\"Cairo, Egypt\"", ReportCsv.escape("Cairo, Egypt"));
        assertEquals("\"5\"\" tablet\"", ReportCsv.escape("5\" tablet"));
    }

    @Test
    void exportContainsEverySectionWithTheDaysFigures() {
        TestHospital h = new TestHospital();
        var visit = h.visitInProgress(h.patient("Mona Hassan"), LocalTime.of(9, 0));
        ok(h.app.hospital().completeConsultation(visit.getId(), draft("Flu", List.of())));

        String csv = ReportCsv.build(h.app.reports(), TODAY.minusDays(6), TODAY);

        assertTrue(csv.startsWith("CareFlow report,"), csv);
        assertTrue(csv.contains("Billed,300.00"), csv);
        assertTrue(csv.contains("Appointments completed,1"), csv);
        assertTrue(csv.contains("Department,Appointments,Completed,Cancelled,Billed"), csv);
        assertTrue(csv.contains("Cardiology,1,1,0,300.00"), csv);
        assertTrue(csv.contains("Dr. Hana Said,Cardiology,1,1,0,100%"), csv);
        assertEquals(7, csv.lines().filter(l -> l.matches("2026-12-\\d\\d,.*")).count(), "one row per day");
    }
}
