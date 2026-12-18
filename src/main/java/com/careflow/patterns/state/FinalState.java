package com.careflow.patterns.state;

import com.careflow.enums.AppointmentStatus;

/** Completed, cancelled and no-show appointments are closed: every action is refused. */
final class FinalState implements AppointmentState {

    private final AppointmentStatus status;

    FinalState(AppointmentStatus status) {
        this.status = status;
    }

    @Override
    public AppointmentStatus status() {
        return status;
    }
}
