package com.careflow.patterns.state;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;

/** Booked: the patient may arrive, cancel, be moved to another slot, or not show up. */
final class BookedState implements AppointmentState {

    @Override
    public AppointmentStatus status() {
        return AppointmentStatus.BOOKED;
    }

    @Override
    public Result<AppointmentStatus> checkIn() {
        return Result.ok(AppointmentStatus.CHECKED_IN);
    }

    @Override
    public Result<AppointmentStatus> cancel() {
        return Result.ok(AppointmentStatus.CANCELLED);
    }

    @Override
    public Result<AppointmentStatus> markNoShow() {
        return Result.ok(AppointmentStatus.NO_SHOW);
    }

    @Override
    public boolean canReschedule() {
        return true;
    }
}
