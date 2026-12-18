package com.careflow.patterns.state;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;

/** In progress: the only way forward is to complete the consultation. */
final class InProgressState implements AppointmentState {

    @Override
    public AppointmentStatus status() {
        return AppointmentStatus.IN_PROGRESS;
    }

    @Override
    public Result<AppointmentStatus> complete() {
        return Result.ok(AppointmentStatus.COMPLETED);
    }
}
