package com.careflow.patterns.observer;

/** Observer pattern - the observer. Implemented by UI views that need live updates. */
@FunctionalInterface
public interface HospitalEventListener {

    void onEvent(HospitalEvent event);
}
