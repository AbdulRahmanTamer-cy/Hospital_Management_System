package com.careflow.model;

import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;

import java.time.Duration;
import java.time.LocalDateTime;

/** A checked-in patient's place in a doctor's waiting queue, e.g. token {@code A-014}. */
public class QueueToken implements Identifiable {

    private String id;
    private String tokenNumber;
    private String appointmentId;
    private String patientId;
    private String doctorId;
    private QueuePriority priority;
    private QueueStatus status = QueueStatus.WAITING;
    private LocalDateTime checkedInAt;
    /** When the token (re)joined the waiting line; used to order patients of equal priority. */
    private LocalDateTime queuedAt;
    private LocalDateTime calledAt;
    private LocalDateTime finishedAt;
    private int missedCalls;

    private QueueToken() {
        // used by the JSON mapper
    }

    public QueueToken(String id, String tokenNumber, String appointmentId, String patientId,
                      String doctorId, QueuePriority priority, LocalDateTime checkedInAt) {
        this.id = id;
        this.tokenNumber = tokenNumber;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.priority = priority;
        this.checkedInAt = checkedInAt;
        this.queuedAt = checkedInAt;
    }

    public void call(LocalDateTime at) {
        status = QueueStatus.CALLED;
        calledAt = at;
    }

    /** The patient did not answer: send them to the back of their priority group. */
    public void requeue(LocalDateTime at) {
        missedCalls++;
        status = QueueStatus.WAITING;
        queuedAt = at;
        calledAt = null;
    }

    public void beginConsultation() {
        status = QueueStatus.IN_CONSULTATION;
    }

    public void finish(QueueStatus finalStatus, LocalDateTime at) {
        status = finalStatus;
        finishedAt = at;
    }

    /** Minutes since check-in, or until the token left the queue. */
    public long waitedMinutes(LocalDateTime now) {
        LocalDateTime end = finishedAt != null ? finishedAt : (calledAt != null ? calledAt : now);
        return Math.max(0, Duration.between(checkedInAt, end).toMinutes());
    }

    @Override
    public String getId() {
        return id;
    }

    public String getTokenNumber() {
        return tokenNumber;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public QueuePriority getPriority() {
        return priority;
    }

    public void setPriority(QueuePriority priority) {
        this.priority = priority;
    }

    public QueueStatus getStatus() {
        return status;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public LocalDateTime getQueuedAt() {
        return queuedAt;
    }

    public LocalDateTime getCalledAt() {
        return calledAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public int getMissedCalls() {
        return missedCalls;
    }
}
