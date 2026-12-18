package com.careflow.patterns.observer;

/**
 * Notification that something changed in the hospital.
 *
 * @param topic   area that changed
 * @param message short human readable description (may be shown as a toast)
 */
public record HospitalEvent(EventTopic topic, String message) {
}
