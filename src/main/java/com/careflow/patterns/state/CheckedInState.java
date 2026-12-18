package com.careflow.patterns.state;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;

/** Checked in: the patient is in the waiting area until a doctor starts the consultation. */
final class CheckedInState implements AppointmentState {

    @Override
    public AppointmentStatus status() {
        return AppointmentStatus.CHECKED_IN;
    }

    @Override
    public Result<AppointmentStatus> start() {
        return Result.ok(AppointmentStatus.IN_PROGRESS);
    }

    @Override
    public Result<AppointmentStatus> cancel() {
        return Result.ok(AppointmentStatus.CANCELLED);
    }

    /** The patient left the waiting area and did not answer when called. */
    @Override
    public Result<AppointmentStatus> markNoShow() {
        return Result.ok(AppointmentStatus.NO_SHOW);
    }
}
