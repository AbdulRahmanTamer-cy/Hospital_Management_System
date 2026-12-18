package com.careflow.repository;

import com.careflow.common.Result;
import com.careflow.enums.Gender;
import com.careflow.enums.LineItemType;
import com.careflow.enums.PaymentMethod;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Patient;
import com.careflow.model.PatientDetails;
import com.careflow.support.TestHospital;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;

import static com.careflow.support.TestHospital.ok;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** JSON file storage: round trips, atomic writes, corruption recovery and transaction rollback. */
class PersistenceTest {

    @TempDir
    Path folder;

    private static Patient patient(String id, String name) {
        return new Patient(id, new PatientDetails(name, "+20 10 1234 5678", "", "", LocalDate.of(1990, 1, 1),
                Gender.MALE, "A+", List.of("Latex"), "", ""), LocalDateTime.of(2026, 12, 1, 9, 0));
    }

    private static List<String> fileNames(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(p -> p.getFileName().toString()).toList();
        }
    }

    @Test
    void everythingSurvivesARestart() {
        TestHospital first = new TestHospital(DataStore.openFolder(folder));
        Patient mona = first.patient("Mona Hassan", "Penicillin");
        var appointment = first.book(mona, LocalTime.of(9, 0));
        first.as("accountant");
        Invoice invoice = ok(first.app.billing().createManual(mona.getId(), "Dressing",
                List.of(new InvoiceLine(LineItemType.OTHER, "Dressing", 2, new BigDecimal("75.00")))));
        ok(first.app.billing().recordPayment(invoice.getId(), new BigDecimal("50.00"), PaymentMethod.CARD, "R-1"));

        DataStore reopened = DataStore.openFolder(folder);

        assertTrue(reopened.warnings().isEmpty(), reopened.warnings().toString());
        Patient loaded = reopened.patients.findById(mona.getId()).orElseThrow();
        assertEquals(List.of("Penicillin"), loaded.getAllergies());
        assertEquals(LocalTime.of(9, 0), reopened.appointments.findById(appointment.getId()).orElseThrow().getStartTime());
        Invoice loadedInvoice = reopened.invoices.findById(invoice.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("100.00").compareTo(loadedInvoice.getBalance()));
        assertEquals("Mona Hassan", loaded.getFullName());
        assertEquals(1, reopened.users.findWhere(u -> u.getUsername().equals("dr.hana")).size(),
                "users of every role are restored through the factory");
    }

    @Test
    void writesLeaveNoTemporaryFilesBehind() throws IOException {
        DataStore store = DataStore.openFolder(folder);
        store.patients.save(patient("P-1001", "Omar Ali"));
        store.patients.save(patient("P-1002", "Sara Adel"));

        List<String> names = fileNames(folder);
        assertTrue(names.contains("patients.json"));
        assertTrue(names.stream().noneMatch(n -> n.endsWith(".tmp")), names.toString());
    }

    @Test
    void aCorruptedFileIsSetAsideAndTheAppStillStarts() throws IOException {
        Files.writeString(folder.resolve("patients.json"), "{ this is not json", StandardCharsets.UTF_8);

        DataStore store = DataStore.openFolder(folder);

        assertEquals(0, store.patients.count());
        assertEquals(1, store.warnings().size());
        assertTrue(store.warnings().get(0).contains("patients.json"), store.warnings().get(0));
        assertTrue(fileNames(folder).stream().anyMatch(n -> n.startsWith("patients.json.corrupt-")), "a backup is kept");
        store.patients.save(patient("P-1001", "Omar Ali"));
        assertEquals(1, DataStore.openFolder(folder).patients.count(), "the store keeps working after recovery");
    }

    @Test
    void damagedRecordsAreSkippedButGoodOnesLoad() throws IOException {
        DataStore store = DataStore.openFolder(folder);
        store.patients.save(patient("P-1001", "Omar Ali"));
        String good = Files.readString(folder.resolve("patients.json"), StandardCharsets.UTF_8).trim();
        String withJunk = good.substring(0, good.length() - 1) + ", {\"id\": 42, \"dateOfBirth\": \"not a date\"}]";
        Files.writeString(folder.resolve("patients.json"), withJunk, StandardCharsets.UTF_8);

        DataStore reopened = DataStore.openFolder(folder);

        assertEquals(1, reopened.patients.count());
        assertTrue(reopened.warnings().get(0).contains("1 damaged record"), reopened.warnings().toString());
    }

    @Test
    void aFailedTransactionRestoresMemoryAndDisk() {
        DataStore store = DataStore.openFolder(folder);
        store.patients.save(patient("P-1001", "Omar Ali"));

        Result<Void> result = store.transactions().inTransaction(() -> {
            store.patients.save(patient("P-1002", "Sara Adel"));
            store.patients.deleteById("P-1001");
            return Result.fail("something later went wrong");
        });

        assertTrue(result.isFailure());
        assertTrue(store.patients.existsById("P-1001"));
        assertFalse(store.patients.existsById("P-1002"));
        DataStore reopened = DataStore.openFolder(folder);
        assertTrue(reopened.patients.existsById("P-1001"), "the file was rewritten from the snapshot");
        assertFalse(reopened.patients.existsById("P-1002"));
    }

    @Test
    void anExceptionInsideATransactionAlsoRollsBack() {
        DataStore store = DataStore.inMemory();

        try {
            store.transactions().inTransaction(() -> {
                store.patients.save(patient("P-1001", "Omar Ali"));
                throw new IllegalStateException("boom");
            });
        } catch (IllegalStateException expected) {
            // the exception still reaches the caller
        }

        assertEquals(0, store.patients.count());
    }

    @Test
    void anUnusableFolderFallsBackToMemoryWithAWarning() throws IOException {
        Path notAFolder = folder.resolve("occupied");
        Files.writeString(notAFolder, "a file where the folder should be", StandardCharsets.UTF_8);

        DataStore store = DataStore.openFolder(notAFolder);

        assertFalse(store.isPersistent());
        assertEquals(1, store.warnings().size());
        store.patients.save(patient("P-1001", "Omar Ali"));
        assertEquals(1, store.patients.count(), "still usable, just not saved");
    }

    @Test
    void readsReturnCopiesSoUnsavedChangesDoNotLeak() {
        DataStore store = DataStore.inMemory();
        store.patients.save(patient("P-1001", "Omar Ali"));

        Patient copy = store.patients.findById("P-1001").orElseThrow();
        copy.apply(new PatientDetails("Changed Name", "+20 10 1234 5678", "", "", LocalDate.of(1990, 1, 1),
                Gender.MALE, "A+", List.of(), "", ""));

        assertEquals("Omar Ali", store.patients.findById("P-1001").orElseThrow().getFullName());
    }
}
