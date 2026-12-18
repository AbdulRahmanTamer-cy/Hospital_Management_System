package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.StockStatus;
import com.careflow.model.Medication;
import com.careflow.model.VitalSigns;
import com.careflow.service.ConsultationDraft;
import com.careflow.service.MedicalTest;
import com.careflow.ui.Ui;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The doctor's consultation form: symptoms, vital signs, diagnosis, notes, requested tests and
 * prescription lines. It only collects input; validation happens in the service when the doctor
 * completes the visit.
 */
final class ConsultationForm {

    private static final double TEST_ITEM_WIDTH = 320;

    private final List<Medication> medications;
    private final TextArea symptoms = area("What the patient reports, onset, duration...");
    private final TextField bloodPressure = Forms.text("120/80");
    private final TextField heartRate = Forms.integer("bpm");
    private final TextField temperature = Forms.decimal("\u00B0C");
    private final TextField oxygen = Forms.integer("%");
    private final TextField diagnosis = Forms.text("e.g. Acute tonsillitis");
    private final TextArea notes = area("Examination findings, advice, follow-up plan...");
    private final List<CheckBox> tests = new ArrayList<>();
    private final Label testsTotal = Ui.label("", "text-muted", "text-small");
    private final VBox lines = Ui.vbox(10);
    private final List<Line> lineEditors = new ArrayList<>();
    private final TextField prescriptionNotes = Forms.text("Notes for the pharmacist (optional)");
    private final Label emptyPrescription = Ui.label("No medication prescribed.", "text-muted", "text-small");

    ConsultationForm(List<Medication> medications) {
        this.medications = medications;
    }

    Node build() {
        VBox vitals = Ui.vbox(8, Ui.label("Vital signs", "field-label"),
                Forms.row(Forms.field("Blood pressure", bloodPressure), Forms.field("Heart rate", heartRate),
                        Forms.field("Temperature", temperature), Forms.field("SpO\u2082", oxygen)));
        vitals.getStyleClass().add("vitals-box");

        FlowPane testGrid = new FlowPane(28, 10);
        for (MedicalTest test : MedicalTest.CATALOG) {
            CheckBox box = new CheckBox(test.name());
            box.setUserData(test);
            box.setFocusTraversable(false);
            box.selectedProperty().addListener((obs, old, on) -> updateTestsTotal());
            tests.add(box);
            HBox item = Ui.hbox(8, box, Ui.spacer(), Ui.label(Money.format(test.price()), "text-muted", "text-small"));
            item.setPrefWidth(TEST_ITEM_WIDTH);
            testGrid.getChildren().add(item);
        }
        updateTestsTotal();

        Button addLine = Ui.outline("Add medication", Feather.PLUS);
        addLine.getStyleClass().add("btn-sm");
        addLine.setOnAction(e -> addLine());
        lines.getChildren().add(emptyPrescription);

        return Ui.vbox(16,
                Forms.field("Symptoms", symptoms),
                vitals,
                Forms.field("Diagnosis *", diagnosis),
                Forms.field("Clinical notes", notes),
                Ui.divider(),
                Ui.vbox(10, Ui.hbox(10, Ui.label("Requested tests", "field-label"), Ui.spacer(), testsTotal), testGrid),
                Ui.divider(),
                Ui.vbox(10, Ui.hbox(10, Ui.label("Prescription", "field-label"), Ui.spacer(), addLine), lines,
                        prescriptionNotes));
    }

    /** Collects what the doctor entered. Numeric fields only accept digits, so parsing is safe. */
    ConsultationDraft draft() {
        BigDecimal temp = Forms.decimalValue(temperature);
        VitalSigns vitals = new VitalSigns(blankToNull(bloodPressure.getText()), Forms.integerValue(heartRate),
                temp == null ? null : temp.doubleValue(), Forms.integerValue(oxygen));
        List<String> requested = tests.stream().filter(CheckBox::isSelected)
                .map(b -> ((MedicalTest) b.getUserData()).name()).toList();
        List<ConsultationDraft.PrescriptionLine> prescription = lineEditors.stream().map(Line::toLine).toList();
        return new ConsultationDraft(symptoms.getText(), vitals, diagnosis.getText(), notes.getText(),
                requested, prescription, prescriptionNotes.getText());
    }

    void focus() {
        symptoms.requestFocus();
    }

    private void updateTestsTotal() {
        BigDecimal total = tests.stream().filter(CheckBox::isSelected)
                .map(b -> ((MedicalTest) b.getUserData()).price()).reduce(BigDecimal.ZERO, BigDecimal::add);
        long count = tests.stream().filter(CheckBox::isSelected).count();
        testsTotal.setText(count == 0 ? "None selected" : count + " selected  \u00B7  " + Money.format(total) + " added to the invoice");
    }

    private void addLine() {
        Line line = new Line();
        lineEditors.add(line);
        lines.getChildren().remove(emptyPrescription);
        lines.getChildren().add(line.node);
        line.medication.requestFocus();
    }

    private void removeLine(Line line) {
        lineEditors.remove(line);
        lines.getChildren().remove(line.node);
        if (lineEditors.isEmpty()) {
            lines.getChildren().add(emptyPrescription);
        }
    }

    private static TextArea area(String prompt) {
        TextArea area = new TextArea();
        area.setPromptText(prompt);
        area.setWrapText(true);
        area.setPrefRowCount(3);
        return area;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static String stockText(Medication m) {
        StockStatus status = m.getStockStatus();
        return switch (status) {
            case OUT_OF_STOCK -> "out of stock";
            case LOW_STOCK -> m.getStockQuantity() + " left (low)";
            default -> m.getStockQuantity() + " in stock";
        };
    }

    /** Editor for one prescription line. */
    private final class Line {
        final ComboBox<Medication> medication = Forms.combo(medications,
                m -> m.getDisplayName() + "  \u00B7  " + stockText(m), "Choose medication");
        final TextField dosage = Forms.text("1 tablet");
        final TextField frequency = Forms.text("3 times daily");
        final TextField days = Forms.integer("Days");
        final TextField quantity = Forms.integer("Qty");
        final TextField instructions = Forms.text("After meals");
        final VBox node;

        Line() {
            days.setText("5");
            quantity.setText("1");
            medication.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(medication, Priority.ALWAYS);
            Button remove = Ui.iconButton(Feather.TRASH_2, "Remove line");
            remove.setOnAction(e -> removeLine(this));
            Label warning = Ui.label("", "text-amber", "text-xs");
            warning.setManaged(false);
            medication.valueProperty().addListener((obs, old, m) -> {
                boolean outOfStock = m != null && m.getStockStatus() == StockStatus.OUT_OF_STOCK;
                warning.setText(outOfStock ? "Out of stock: the pharmacy cannot dispense this until it is restocked." : "");
                warning.setManaged(outOfStock);
            });
            quantity.setPrefWidth(70);
            days.setPrefWidth(70);
            HBox top = Ui.hbox(8, Icons.of(Feather.PACKAGE, 15, "icon-muted"), medication,
                    quantity, remove);
            top.setAlignment(Pos.CENTER_LEFT);
            node = Ui.vbox(8, top, Forms.row(Forms.field("Dosage", dosage), Forms.field("Frequency", frequency),
                    Forms.field("Days", days), Forms.field("Instructions", instructions)), warning);
            node.getStyleClass().add("vitals-box");
        }

        ConsultationDraft.PrescriptionLine toLine() {
            Medication m = medication.getValue();
            Integer d = Forms.integerValue(days);
            Integer q = Forms.integerValue(quantity);
            return new ConsultationDraft.PrescriptionLine(m == null ? null : m.getId(), dosage.getText(),
                    frequency.getText(), d == null ? 0 : d, q == null ? 0 : q, instructions.getText());
        }
    }
}
