package com.careflow.patterns.state;

import com.careflow.enums.AppointmentStatus;

import java.util.EnumMap;
import java.util.Map;

/** Looks up the (stateless, shared) state object for a persisted {@link AppointmentStatus}. */
public final class AppointmentStates {

    private static final Map<AppointmentStatus, AppointmentState> STATES = new EnumMap<>(AppointmentStatus.class);

    static {
        STATES.put(AppointmentStatus.BOOKED, new BookedState());
        STATES.put(AppointmentStatus.CHECKED_IN, new CheckedInState());
        STATES.put(AppointmentStatus.IN_PROGRESS, new InProgressState());
        STATES.put(AppointmentStatus.COMPLETED, new FinalState(AppointmentStatus.COMPLETED));
        STATES.put(AppointmentStatus.CANCELLED, new FinalState(AppointmentStatus.CANCELLED));
        STATES.put(AppointmentStatus.NO_SHOW, new FinalState(AppointmentStatus.NO_SHOW));
    }

    private AppointmentStates() {
    }

    public static AppointmentState of(AppointmentStatus status) {
        return STATES.get(status);
    }
}
