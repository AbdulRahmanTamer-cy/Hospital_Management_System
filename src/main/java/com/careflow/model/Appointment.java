package com.careflow.model;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;
import com.careflow.patterns.state.AppointmentState;
import com.careflow.patterns.state.AppointmentStates;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * A booked visit of a patient to a doctor.
 *
 * <p>This is the <i>context</i> of the State pattern: lifecycle methods ask the current
 * {@link AppointmentState} whether the action is allowed and which status comes next.</p>
 */
public class Appointment implements Identifiable {

    private String id;
    private String patientId;
    private String doctorId;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private String reason;
    private AppointmentStatus status = AppointmentStatus.BOOKED;
    private LocalDateTime createdAt;
    private LocalDateTime checkedInAt;
    private LocalDateTime completedAt;
    private String cancellationReason;

    private Appointment() {
        // used by the JSON mapper
    }

    public Appointment(String id, String patientId, String doctorId, LocalDate date,
                       LocalTime startTime, LocalTime endTime, String reason, LocalDateTime createdAt) {
        this.id = id;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public AppointmentState state() {
        return AppointmentStates.of(status);
    }

    public Result<Void> checkIn(LocalDateTime at) {
        Result<Void> moved = moveTo(state().checkIn());
        if (moved.isOk()) {
            checkedInAt = at;
        }
        return moved;
    }

    public Result<Void> start() {
        return moveTo(state().start());
    }

    public Result<Void> complete(LocalDateTime at) {
        Result<Void> moved = moveTo(state().complete());
        if (moved.isOk()) {
            completedAt = at;
        }
        return moved;
    }

    public Result<Void> cancel(String why) {
        Result<Void> moved = moveTo(state().cancel());
        if (moved.isOk()) {
            cancellationReason = why;
        }
        return moved;
    }

    public Result<Void> markNoShow() {
        return moveTo(state().markNoShow());
    }

    public Result<Void> reschedule(LocalDate newDate, LocalTime newStart, LocalTime newEnd) {
        if (!state().canReschedule()) {
            return Result.fail("Only booked appointments can be rescheduled. This one is "
                    + status.label().toLowerCase() + ".");
        }
        this.date = newDate;
        this.startTime = newStart;
        this.endTime = newEnd;
        return Result.ok();
    }

    private Result<Void> moveTo(Result<AppointmentStatus> transition) {
        if (transition.isFailure()) {
            return transition.castFailure();
        }
        this.status = transition.value();
        return Result.ok();
    }

    /** Whether this appointment and {@code [from, to)} on {@code day} overlap in time. */
    public boolean overlaps(LocalDate day, LocalTime from, LocalTime to) {
        return date.equals(day) && startTime.isBefore(to) && from.isBefore(endTime);
    }

    public LocalDateTime startsAt() {
        return LocalDateTime.of(date, startTime);
    }

    @Override
    public String getId() {
        return id;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDoctorId() {
        return doctorId;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getReason() {
        return reason;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }
}
