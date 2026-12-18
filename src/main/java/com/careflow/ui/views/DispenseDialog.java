package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.Permission;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reviews a prescription at the pharmacy counter. Quantities default to what can be handed over
 * now (the smaller of what is left on the prescription and what is in stock), so partial
 * dispensing is the natural outcome when stock runs short.
 */
public final class DispenseDialog {

    private DispenseDialog() {
    }

    public static void open(ViewContext ctx, Prescription prescription) {
        boolean canDispense = ctx.can(Permission.DISPENSE_MEDICATION) && prescription.getStatus().isOpen();
        Patient patient = ctx.app().patients().find(prescription.getPatientId()).orElse(null);
        String patientName = patient == null ? prescription.getPatientId() : patient.getFullName();
        ModalDialog dialog = new ModalDialog("Prescription " + prescription.getId(),
                "Written by " + ctx.app().doctors().nameOf(prescription.getDoctorId()) + " on "
                        + Formats.dateTime(prescription.getCreatedAt()), 760);

        HBox who = Ui.hbox(12, new Avatar(patientName, 34),
                Ui.grow(Ui.twoLine(patientName, prescription.getPatientId())), StatusBadge.of(prescription.getStatus()));
        who.setAlignment(Pos.CENTER_LEFT);
        who.getStyleClass().add("mini-stat");
        dialog.body(who);
        if (patient != null && patient.hasAllergies()) {
            dialog.body(new AlertBanner(Tone.ROSE, Feather.ALERT_TRIANGLE,
                    "Allergies: " + String.join(", ", patient.getAllergies()), "Double-check every item before handing it over."));
        }

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        ColumnConstraints grow = new ColumnConstraints();
        grow.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(grow, new ColumnConstraints(), new ColumnConstraints(),
                new ColumnConstraints(), new ColumnConstraints());
        String[] headers = {"Medication", "Prescribed", "Given", "In stock", "Give now"};
        for (int c = 0; c < headers.length; c++) {
            grid.add(Ui.label(headers[c], "field-label"), c, 0);
        }

        Map<Integer, TextField> inputs = new LinkedHashMap<>();
        List<PrescriptionItem> items = prescription.getItems();
        Label total = Ui.label("", "text-semibold");
        Runnable updateTotal = () -> total.setText(Money.format(totalFor(ctx, items, inputs)));
        for (int i = 0; i < items.size(); i++) {
            PrescriptionItem item = items.get(i);
            Optional<Medication> medication = ctx.app().pharmacy().medication(item.getMedicationId());
            int stock = medication.map(Medication::getStockQuantity).orElse(0);
            int row = i + 1;
            grid.add(Ui.twoLine(item.getMedicationName(), item.getDosage() + ", " + item.getFrequency() + " for "
                    + item.getDurationDays() + " days" + (item.getInstructions() == null || item.getInstructions().isBlank() ? "" : " - " + item.getInstructions())), 0, row);
            grid.add(Ui.label(String.valueOf(item.getQuantity()), "text-medium"), 1, row);
            grid.add(Ui.label(String.valueOf(item.getDispensedQuantity()), "text-secondary"), 2, row);
            HBox stockCell = Ui.hbox(6, Ui.label(String.valueOf(stock), "text-medium"),
                    medication.map(m -> (Node) StatusBadge.of(m.getStockStatus())).orElse(Ui.label("missing", "text-rose")));
            grid.add(stockCell, 3, row);
            if (canDispense && !item.isFullyDispensed()) {
                TextField quantity = Forms.integer("0");
                quantity.setPrefWidth(70);
                quantity.setText(String.valueOf(Math.min(item.remainingQuantity(), stock)));
                quantity.textProperty().addListener((obs, old, text) -> updateTotal.run());
                inputs.put(i, quantity);
                grid.add(quantity, 4, row);
            } else {
                grid.add(Ui.label(item.isFullyDispensed() ? "Done" : "-", "text-muted", "text-small"), 4, row);
            }
        }
        updateTotal.run();
        VBox itemsBox = Ui.vbox(10, grid);
        itemsBox.getStyleClass().add("vitals-box");
        dialog.body(itemsBox);
        if (prescription.getNotes() != null && !prescription.getNotes().isBlank()) {
            dialog.body(Forms.field("Doctor's notes", Ui.wrapping(prescription.getNotes(), "text-secondary")));
        }
        if (prescription.getRejectionReason() != null) {
            dialog.body(new AlertBanner(Tone.ROSE, Feather.SLASH, "Rejected", prescription.getRejectionReason()));
        }

        if (!canDispense) {
            dialog.primaryAction("Done", dialog::close);
            ctx.open(dialog);
            return;
        }
        HBox totalBox = Ui.hbox(8, Ui.label("Billed to patient", "text-muted", "text-small"), total);
        totalBox.setAlignment(Pos.CENTER_LEFT);
        Button reject = Ui.button("Reject", Feather.SLASH, "btn-ghost");
        reject.getStyleClass().add("text-rose");
        reject.setOnAction(e -> {
            dialog.close();
            reject(ctx, prescription);
        });
        dialog.footerLeft(Ui.hbox(16, reject, totalBox));
        dialog.cancelAction();
        dialog.primaryAction("Dispense", () -> {
            Map<Integer, Integer> quantities = new LinkedHashMap<>();
            inputs.forEach((index, field) -> quantities.put(index, Optional.ofNullable(Forms.integerValue(field)).orElse(0)));
            ctx.submit(dialog, () -> ctx.app().hospital().dispense(prescription.getId(), quantities),
                    "Medication dispensed", receipt -> receipt.outcome().records().size() + " item(s) handed to " + patientName
                            + ". Invoice " + receipt.invoice().getId() + " for " + Money.format(receipt.invoice().getTotal())
                            + (receipt.outcome().prescription().getStatus().isOpen() ? ". The rest stays pending." : "."),
                    receipt -> { });
        });
        ctx.open(dialog);
    }

    private static BigDecimal totalFor(ViewContext ctx, List<PrescriptionItem> items, Map<Integer, TextField> inputs) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Integer, TextField> entry : new ArrayList<>(inputs.entrySet())) {
            Integer quantity = Forms.integerValue(entry.getValue());
            if (quantity == null || quantity <= 0) {
                continue;
            }
            BigDecimal price = ctx.app().pharmacy().medication(items.get(entry.getKey()).getMedicationId())
                    .map(Medication::getUnitPrice).orElse(BigDecimal.ZERO);
            total = total.add(price.multiply(BigDecimal.valueOf(quantity)));
        }
        return total;
    }

    static void reject(ViewContext ctx, Prescription prescription) {
        ModalDialog dialog = new ModalDialog("Reject " + prescription.getId() + "?",
                "The prescription is closed without dispensing. The doctor sees the reason in the patient file.", 460);
        TextField reason = Forms.text("e.g. Interaction with current medication");
        dialog.body(Forms.field("Reason *", reason));
        dialog.cancelAction();
        dialog.dangerAction("Reject prescription", () -> ctx.submit(dialog,
                () -> ctx.app().pharmacy().reject(prescription.getId(), reason.getText()),
                "Prescription rejected", p -> p.getId() + " was closed", p -> { }));
        ctx.open(dialog);
    }
}
