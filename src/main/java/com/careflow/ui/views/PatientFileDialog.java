package com.careflow.ui.views;

import com.careflow.ui.ViewContext;
import com.careflow.ui.components.ModalDialog;

/** The patient file: demographics, visits, appointments, prescriptions and invoices. */
public final class PatientFileDialog {

    private PatientFileDialog() {
    }

    public static void open(ViewContext ctx, String patientId) {
        ctx.open(new ModalDialog("Patient " + patientId, "Patient file coming soon", 600));
    }
}
