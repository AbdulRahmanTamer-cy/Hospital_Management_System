package com.careflow.ui;

/** Lets views move between pages without knowing about the shell. */
public interface Navigator {

    void go(Page page);

    /** Opens the patient file for {@code patientId} on top of the current page. */
    void openPatient(String patientId);
}
