package com.careflow.patterns.observer;

/** What changed. Listeners subscribe only to the topics they display. */
public enum EventTopic {
    PATIENTS,
    DIRECTORY,
    APPOINTMENTS,
    QUEUE,
    CLINICAL,
    PHARMACY,
    STOCK_ALERT,
    BILLING,
    ACTIVITY,
    USERS,
    SETTINGS
}
