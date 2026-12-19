package com.careflow.patterns.facade;

import com.careflow.common.Result;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.LineItemType;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Doctor;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.QueueToken;
import com.careflow.repository.TransactionManager;
import com.careflow.service.ActivityLog;
import com.careflow.service.AppointmentService;
import com.careflow.service.BillingService;
import com.careflow.service.ConsultationDraft;
import com.careflow.service.ConsultationService;
import com.careflow.service.DoctorService;
import com.careflow.service.MedicalTest;
import com.careflow.service.PatientService;
import com.careflow.service.PharmacyService;
import com.careflow.service.QueueService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * <b>Facade pattern</b> - one entry point for the hospital workflows that span several services.
 *
 * <p>Checking a patient in, for example, must move the appointment to CHECKED_IN, issue a queue
 * token and log the activity - and must do all three or none. Completing a consultation touches
 * five services. The UI calls a single method here instead of coordinating services itself, and
 * every workflow runs inside a transaction so a failure part-way leaves no half-finished data.</p>
 */
public final class HospitalFacade {

    private final PatientService patients;
    private final DoctorService doctors;
    private final AppointmentService appointments;
    private final QueueService queue;
    private final ConsultationService consultations;
    private final PharmacyService pharmacy;
    private final BillingService billing;
    private final ActivityLog activity;
    private final TransactionManager transactions;

    public HospitalFacade(PatientService patients, DoctorService doctors, AppointmentService appointments,
                          QueueService queue, ConsultationService consultations, PharmacyService pharmacy,
                          BillingService billing, ActivityLog activity, TransactionManager transactions) {
        this.patients = patients;
        this.doctors = doctors;
        this.appointments = appointments;
        this.queue = queue;
        this.consultations = consultations;
        this.pharmacy = pharmacy;
        this.billing = billing;
        this.activity = activity;
        this.transactions = transactions;
    }

    /** Result of a completed visit. */
    public record CompletedVisit(Consultation consultation, Prescription prescription, Invoice invoice) {
    }

    /** Result of a dispensing action, including the pharmacy invoice it produced. */
    public record DispenseReceipt(PharmacyService.DispenseOutcome outcome, Invoice invoice) {
    }

    /** Everything known about a patient, for the patient file screen. */
    public record PatientFile(Patient patient, List<Appointment> appointments, List<Consultation> consultations,
                              List<Prescription> prescriptions, List<Invoice> invoices) {
    }

    // ------------------------------------------------------------ front desk

    public Result<Appointment> bookAppointment(String patientId, String doctorId, LocalDate date,
                                               LocalTime start, String reason) {
        return transactions.inTransaction(() -> appointments.book(patientId, doctorId, date, start, reason));
    }

    /** Moves a booked appointment to another slot (only booked appointments can move). */
    public Result<Appointment> rescheduleAppointment(String appointmentId, LocalDate newDate, LocalTime newStart) {
        return transactions.inTransaction(() -> appointments.reschedule(appointmentId, newDate, newStart));
    }

    /**
     * Patient arrived: mark the appointment checked in and give them a queue token.
     *
     * <p>Refused when the appointment is not booked, or when the patient already holds an active
     * token (waiting, called or with a doctor) for this or any other appointment.</p>
     */
    public Result<QueueToken> checkIn(String appointmentId, QueuePriority priority) {
        return transactions.inTransaction(() -> {
            Optional<Appointment> appointment = appointmentId == null ? Optional.empty() : appointments.find(appointmentId);
            if (appointment.isPresent() && appointment.get().getStatus() == AppointmentStatus.BOOKED) {
                Optional<QueueToken> held = queue.activeForPatient(appointment.get().getPatientId());
                if (held.isPresent()) {
                    return Result.fail(QueueService.alreadyQueuedMessage(patientName(appointment.get().getPatientId()),
                            held.get(), doctors.nameOf(held.get().getDoctorId())));
                }
            }
            Result<Appointment> checkedIn = appointments.checkIn(appointmentId);
            if (checkedIn.isFailure()) {
                return checkedIn.castFailure();
            }
            Result<QueueToken> token = queue.enqueue(checkedIn.value(), priority);
            if (token.isFailure()) {
                return token;
            }
            activity.record(ActivityCategory.QUEUE, patientName(checkedIn.value().getPatientId()) + " checked in as "
                    + token.value().getTokenNumber() + " for " + doctors.nameOf(checkedIn.value().getDoctorId())
                    + (priority == QueuePriority.NORMAL ? "" : " (" + priority.label().toLowerCase() + " priority)"));
            return token;
        });
    }

    /** Cancels an appointment and, if the patient was already waiting, takes them out of the queue. */
    public Result<Appointment> cancelAppointment(String appointmentId, String reason) {
        return transactions.inTransaction(() -> {
            Result<Appointment> cancelled = appointments.cancel(appointmentId, reason);
            if (cancelled.isFailure()) {
                return cancelled;
            }
            Result<Void> released = releaseToken(appointmentId, QueueStatus.DONE);
            return released.isFailure() ? released.castFailure() : cancelled;
        });
    }

    /** Closes an appointment as a no-show and takes the patient out of the queue if they were in it. */
    public Result<Appointment> markNoShow(String appointmentId) {
        return transactions.inTransaction(() -> {
            Result<Appointment> noShow = appointments.markNoShow(appointmentId);
            if (noShow.isFailure()) {
                return noShow;
            }
            Result<Void> released = releaseToken(appointmentId, QueueStatus.NO_SHOW);
            return released.isFailure() ? released.castFailure() : noShow;
        });
    }

    // ------------------------------------------------------------ doctor

    public Result<QueueToken> callNextPatient(String doctorId) {
        return transactions.inTransaction(() -> {
            Result<QueueToken> called = queue.callNext(doctorId);
            if (called.isOk()) {
                activity.record(ActivityCategory.QUEUE, doctors.nameOf(doctorId) + " called "
                        + called.value().getTokenNumber() + " - " + patientName(called.value().getPatientId()));
            }
            return called;
        });
    }

    /** The called patient did not come; re-queue them or, after repeated misses, mark a no-show. */
    public Result<QueueService.MissedCall> patientDidNotRespond(String tokenId) {
        return transactions.inTransaction(() -> {
            Result<QueueService.MissedCall> missed = queue.markNoResponse(tokenId);
            if (missed.isFailure()) {
                return missed;
            }
            QueueToken token = missed.value().token();
            if (missed.value().outcome() == QueueService.MissedCallOutcome.NO_SHOW) {
                Result<Appointment> noShow = appointments.noShowFromQueue(token.getAppointmentId());
                if (noShow.isFailure()) {
                    return noShow.castFailure();
                }
                activity.record(ActivityCategory.QUEUE, token.getTokenNumber() + " did not respond after "
                        + token.getMissedCalls() + " calls - marked as no-show");
            } else {
                activity.record(ActivityCategory.QUEUE, token.getTokenNumber() + " did not respond and was moved back in the queue");
            }
            return missed;
        });
    }

    /** The called patient is in the room: start the consultation. */
    public Result<Appointment> startConsultation(String tokenId) {
        return transactions.inTransaction(() -> {
            Result<QueueToken> token = queue.beginConsultation(tokenId);
            if (token.isFailure()) {
                return token.castFailure();
            }
            Result<Appointment> started = appointments.start(token.value().getAppointmentId());
            if (started.isOk()) {
                activity.record(ActivityCategory.CLINICAL, doctors.nameOf(started.value().getDoctorId())
                        + " started a consultation with " + patientName(started.value().getPatientId()));
            }
            return started;
        });
    }

    /**
     * Records the consultation and prescription, completes the appointment, releases the queue
     * token and bills the consultation fee plus any requested tests - all or nothing.
     */
    public Result<CompletedVisit> completeConsultation(String appointmentId, ConsultationDraft draft) {
        return transactions.inTransaction(() -> {
            Appointment appointment = appointments.find(appointmentId).orElse(null);
            if (appointment == null) {
                return Result.fail("Appointment not found.");
            }
            if (appointment.getStatus() != AppointmentStatus.IN_PROGRESS) {
                return Result.fail("Start the consultation before completing it.");
            }
            Result<ConsultationService.Outcome> recorded = consultations.record(appointmentId,
                    appointment.getPatientId(), appointment.getDoctorId(), draft);
            if (recorded.isFailure()) {
                return recorded.castFailure();
            }
            Result<Appointment> completed = appointments.complete(appointmentId);
            if (completed.isFailure()) {
                return completed.castFailure();
            }
            Result<Void> released = releaseToken(appointmentId, QueueStatus.DONE);
            if (released.isFailure()) {
                return released.castFailure();
            }

            Doctor doctor = doctors.find(appointment.getDoctorId()).orElseThrow();
            Consultation consultation = recorded.value().consultation();
            List<InvoiceLine> lines = new ArrayList<>();
            lines.add(new InvoiceLine(LineItemType.CONSULTATION, "Consultation - " + doctor.getFullName(), 1,
                    doctor.getConsultationFee()));
            for (String test : consultation.getRequestedTests()) {
                BigDecimal price = MedicalTest.byName(test).map(MedicalTest::price).orElse(BigDecimal.ZERO);
                lines.add(new InvoiceLine(LineItemType.TEST, test, 1, price));
            }
            Result<Invoice> invoice = billing.issue(appointment.getPatientId(), "Visit with " + doctor.getFullName(),
                    consultation.getId(), lines);
            if (invoice.isFailure()) {
                return invoice.castFailure();
            }
            activity.record(ActivityCategory.CLINICAL, doctor.getFullName() + " completed a consultation with "
                    + patientName(appointment.getPatientId()) + " - " + consultation.getDiagnosis());
            return Result.ok(new CompletedVisit(consultation, recorded.value().prescription(), invoice.value()));
        });
    }

    // ------------------------------------------------------------ pharmacy

    /** Dispenses medication, updates stock and bills the patient for what was handed over. */
    public Result<DispenseReceipt> dispense(String prescriptionId, Map<Integer, Integer> quantities) {
        return transactions.inTransaction(() -> {
            Result<PharmacyService.DispenseOutcome> outcome = pharmacy.dispense(prescriptionId, quantities);
            if (outcome.isFailure()) {
                return outcome.castFailure();
            }
            Prescription prescription = outcome.value().prescription();
            List<InvoiceLine> lines = outcome.value().records().stream()
                    .map(r -> new InvoiceLine(LineItemType.MEDICATION, r.medicationName(), r.quantity(), r.unitPrice()))
                    .toList();
            Result<Invoice> invoice = billing.issue(prescription.getPatientId(), "Pharmacy - " + prescription.getId(),
                    prescription.getConsultationId(), lines);
            if (invoice.isFailure()) {
                return invoice.castFailure();
            }
            return Result.ok(new DispenseReceipt(outcome.value(), invoice.value()));
        });
    }

    // ------------------------------------------------------------ billing

    /** Sets an invoice's discount and insurance coverage together: both are applied or neither. */
    public Result<Invoice> adjustInvoice(String invoiceId, BigDecimal discountPercent, BigDecimal coveragePercent,
                                         String insuranceProvider) {
        return transactions.inTransaction(() -> {
            Result<Invoice> discounted = billing.applyDiscount(invoiceId, discountPercent);
            if (discounted.isFailure()) {
                return discounted;
            }
            return billing.applyInsurance(invoiceId, coveragePercent, insuranceProvider);
        });
    }

    // ------------------------------------------------------------ patient file

    public Optional<PatientFile> patientFile(String patientId) {
        return patients.find(patientId).map(patient -> new PatientFile(patient,
                appointments.forPatient(patientId),
                consultations.historyFor(patientId),
                consultations.prescriptionsFor(patientId),
                billing.forPatient(patientId)));
    }

    /** Takes the appointment's active queue token, if any, out of the queue with the given status. */
    private Result<Void> releaseToken(String appointmentId, QueueStatus finalStatus) {
        Optional<QueueToken> token = queue.forAppointment(appointmentId).filter(t -> t.getStatus().isActive());
        if (token.isEmpty()) {
            return Result.ok();
        }
        Result<QueueToken> closed = queue.close(token.get().getId(), finalStatus);
        return closed.isFailure() ? closed.castFailure() : Result.ok();
    }

    private String patientName(String patientId) {
        return patients.find(patientId).map(Patient::getFullName).orElse(patientId);
    }
}
