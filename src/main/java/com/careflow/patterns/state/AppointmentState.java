package com.careflow.patterns.state;

import com.careflow.common.Result;
import com.careflow.enums.AppointmentStatus;

/**
 * <b>State pattern</b> - one implementation per {@link AppointmentStatus}.
 *
 * <p>Every lifecycle action is refused by default; each concrete state only overrides the
 * transitions that are legal from it. This keeps the rules in one small class per status instead
 * of a large switch statement spread across services.</p>
 *
 * <p>Each method returns the status the appointment moves to, or a failure explaining why the
 * action is not allowed.</p>
 */
public interface AppointmentState {

    AppointmentStatus status();

    default Result<AppointmentStatus> checkIn() {
        return refuse("check in");
    }

    default Result<AppointmentStatus> start() {
        return refuse("start");
    }

    default Result<AppointmentStatus> complete() {
        return refuse("complete");
    }

    default Result<AppointmentStatus> cancel() {
        return refuse("cancel");
    }

    default Result<AppointmentStatus> markNoShow() {
        return refuse("mark as no-show");
    }

    /** Only appointments that have not started yet can move to another time slot. */
    default boolean canReschedule() {
        return false;
    }

    private Result<AppointmentStatus> refuse(String action) {
        return Result.fail("Cannot " + action + " an appointment that is "
                + status().label().toLowerCase() + ".");
    }
}
