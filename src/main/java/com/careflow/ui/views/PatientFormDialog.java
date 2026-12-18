package com.careflow.ui.views;

import com.careflow.enums.Gender;
import com.careflow.model.Patient;
import com.careflow.model.PatientDetails;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Register a new patient or edit an existing one. */
public final class PatientFormDialog {

    private static final List<String> BLOOD_TYPES = List.of("Unknown", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-");

    private PatientFormDialog() {
    }

    /** @param existing the patient to edit, or {@code null} to register a new one */
    public static void open(ViewContext ctx, Patient existing, Consumer<Patient> onSaved) {
        boolean editing = existing != null;
        PatientDetails current = editing ? existing.toDetails() : null;

        TextField name = Forms.text("e.g. Mona Hassan", editing ? current.fullName() : "");
        TextField phone = Forms.text("+20 10 1234 5678", editing ? current.phone() : "");
        TextField email = Forms.text("name@example.com", editing ? current.email() : "");
        DatePicker dob = new DatePicker(editing ? current.dateOfBirth() : null);
        dob.setPromptText("Date of birth");
        dob.setMaxWidth(Double.MAX_VALUE);
        LocalDate today = ctx.today();
        dob.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isAfter(today));
            }
        });
        ComboBox<Gender> gender = Forms.combo(Arrays.asList(Gender.values()), Gender::label, "Select");
        ComboBox<String> blood = Forms.combo(BLOOD_TYPES, s -> s, "Unknown");
        TextField address = Forms.text("Street, district, city", editing ? current.address() : "");
        TextField allergies = Forms.text("e.g. Penicillin, Latex", editing ? String.join(", ", current.allergies()) : "");
        TextField contactName = Forms.text("Full name", editing ? current.emergencyContactName() : "");
        TextField contactPhone = Forms.text("Phone", editing ? current.emergencyContactPhone() : "");
        if (editing) {
            gender.setValue(current.gender());
            blood.setValue(current.bloodType() == null ? "Unknown" : current.bloodType());
        }

        ModalDialog dialog = new ModalDialog(editing ? "Edit " + existing.getFullName() : "Register patient",
                editing ? existing.getId() + "  \u00B7  Changes are saved to the patient's record."
                        : "A unique patient ID is generated automatically. Fields marked * are required.", 620);
        dialog.body(
                Forms.field("Full name *", name),
                Forms.row(Forms.field("Phone *", phone), Forms.field("Email", email)),
                Forms.row(Forms.field("Date of birth *", dob), Forms.field("Gender *", gender), Forms.field("Blood type", blood)),
                Forms.field("Address", address),
                Forms.field("Allergies", allergies, "Separate multiple allergies with commas. Doctors are warned before prescribing."),
                Forms.row(Forms.field("Emergency contact", contactName), Forms.field("Emergency phone", contactPhone)));
        dialog.cancelAction();
        dialog.primaryAction(editing ? "Save changes" : "Register patient", () -> {
            LocalDate birth = Forms.dateValue(dob);
            List<String> allergyList = Arrays.stream(allergies.getText().split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            String bloodType = blood.getValue() == null || "Unknown".equals(blood.getValue()) ? null : blood.getValue();
            PatientDetails details = new PatientDetails(name.getText(), phone.getText(), email.getText(), address.getText(),
                    birth, gender.getValue(), bloodType, allergyList, contactName.getText(), contactPhone.getText());
            ctx.submit(dialog,
                    () -> editing ? ctx.app().patients().update(existing.getId(), details) : ctx.app().patients().register(details),
                    editing ? "Patient updated" : "Patient registered",
                    p -> p.getFullName() + " (" + p.getId() + ")",
                    onSaved);
        });
        ctx.open(dialog);
    }
}
