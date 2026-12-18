package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.LineItemType;
import com.careflow.enums.Permission;
import com.careflow.enums.PaymentMethod;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Patient;
import com.careflow.model.Payment;
import com.careflow.patterns.decorator.InvoiceCharge;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatusBadge;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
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
import java.util.Comparator;
import java.util.List;

/**
 * Invoice detail with its price breakdown, plus the payment, adjustment and manual-invoice
 * dialogs. The breakdown is read from the invoice's {@link InvoiceCharge} chain (Decorator
 * pattern): subtotal of the line items, then one row per discount or insurance decorator.
 */
public final class InvoiceDialogs {

    private InvoiceDialogs() {
    }

    // ---------------------------------------------------------------- detail

    public static void open(ViewContext ctx, Invoice invoice) {
        String patientName = patientName(ctx, invoice.getPatientId());
        ModalDialog dialog = new ModalDialog("Invoice " + invoice.getId(),
                invoice.getTitle() + "  \u00B7  issued " + Formats.dateTime(invoice.getCreatedAt()), 640);

        HBox who = Ui.hbox(12, new Avatar(patientName, 34), Ui.grow(Ui.twoLine(patientName, invoice.getPatientId())),
                StatusBadge.of(invoice.getState()));
        who.setAlignment(Pos.CENTER_LEFT);
        who.getStyleClass().add("mini-stat");

        GridPane lines = grid();
        String[] headers = {"Item", "Qty", "Unit price", "Amount"};
        for (int c = 0; c < headers.length; c++) {
            lines.add(Ui.label(headers[c], "field-label"), c, 0);
        }
        int row = 1;
        for (InvoiceLine line : invoice.getLines()) {
            lines.add(Ui.twoLine(line.description(), line.type().label()), 0, row);
            lines.add(Ui.label(String.valueOf(line.quantity())), 1, row);
            lines.add(Ui.label(Money.format(line.unitPrice()), "text-secondary"), 2, row);
            lines.add(right(Money.format(line.total()), "text-medium"), 3, row);
            row++;
        }
        VBox linesBox = Ui.vbox(0, lines);
        linesBox.getStyleClass().add("vitals-box");

        VBox breakdown = Ui.vbox(8);
        breakdown.getChildren().add(breakdownRow("Subtotal", Money.format(invoice.getSubtotal()), false));
        for (InvoiceCharge.Adjustment adjustment : invoice.charge().adjustments()) {
            breakdown.getChildren().add(breakdownRow(adjustment.label(), signed(adjustment.delta()), false));
        }
        breakdown.getChildren().add(breakdownRow("Total", Money.format(invoice.getTotal()), true));
        breakdown.getChildren().add(breakdownRow("Paid", Money.format(invoice.getAmountPaid()), false));
        breakdown.getChildren().add(breakdownRow("Balance due", Money.format(invoice.getBalance()), true));

        dialog.body(who, linesBox, breakdown);

        if (!invoice.getPayments().isEmpty()) {
            VBox payments = Ui.vbox(8, Ui.label("Payments", "field-label"));
            invoice.getPayments().stream().sorted(Comparator.comparing(Payment::paidAt)).forEach(p -> {
                HBox line = Ui.hbox(10, Ui.grow(Ui.twoLine(p.method().label() + (p.reference() == null || p.reference().isBlank()
                                ? "" : "  \u00B7  " + p.reference()), Formats.dateTime(p.paidAt()) + "  \u00B7  " + p.recordedBy())),
                        Ui.label(Money.format(p.amount()), "text-medium", "text-emerald"));
                line.setAlignment(Pos.CENTER_LEFT);
                payments.getChildren().add(line);
            });
            dialog.body(payments);
        }

        boolean manage = ctx.can(Permission.MANAGE_BILLING);
        if (manage) {
            Button adjust = Ui.ghost("Discount & insurance", Feather.PERCENT);
            adjust.setOnAction(e -> {
                dialog.close();
                adjust(ctx, invoice);
            });
            dialog.footerLeft(adjust);
        }
        if (manage && invoice.getState() != InvoiceState.PAID) {
            dialog.secondaryAction("Close", dialog::close);
            dialog.primaryAction("Record payment", () -> {
                dialog.close();
                pay(ctx, invoice);
            });
        } else {
            dialog.primaryAction("Done", dialog::close);
        }
        ctx.open(dialog);
    }

    // ---------------------------------------------------------------- payment

    public static void pay(ViewContext ctx, Invoice invoice) {
        ModalDialog dialog = new ModalDialog("Record payment",
                invoice.getId() + "  \u00B7  " + patientName(ctx, invoice.getPatientId()) + "  \u00B7  balance "
                        + Money.format(invoice.getBalance()), 480);
        TextField amount = Forms.decimal("0.00");
        amount.setText(invoice.getBalance().toPlainString());
        Segmented<PaymentMethod> method = new Segmented<>();
        for (PaymentMethod m : PaymentMethod.values()) {
            method.add(m.label(), m);
        }
        TextField reference = Forms.text("Receipt or transaction number (optional)");
        Button full = Ui.button("Full balance", null, "link-button");
        full.setOnAction(e -> amount.setText(invoice.getBalance().toPlainString()));
        dialog.body(Forms.field("Amount (" + Money.CURRENCY + ") *", amount, "Partial payments are allowed; the rest stays due."),
                full,
                Ui.vbox(6, Ui.label("Method", "field-label"), method),
                Forms.field("Reference", reference));
        dialog.cancelAction();
        dialog.primaryAction("Record payment", () -> ctx.submit(dialog,
                () -> ctx.app().billing().recordPayment(invoice.getId(), Forms.decimalValue(amount), method.selected(),
                        reference.getText()),
                "Payment recorded", inv -> inv.getState() == InvoiceState.PAID
                        ? inv.getId() + " is now fully paid"
                        : Money.format(inv.getBalance()) + " still due on " + inv.getId(),
                inv -> { }));
        ctx.open(dialog);
    }

    // ---------------------------------------------------------------- adjustments

    public static void adjust(ViewContext ctx, Invoice invoice) {
        ModalDialog dialog = new ModalDialog("Discount & insurance",
                invoice.getId() + "  \u00B7  subtotal " + Money.format(invoice.getSubtotal()), 480);
        TextField discount = Forms.decimal("0");
        discount.setText(plain(invoice.getDiscountPercent()));
        TextField coverage = Forms.decimal("0");
        coverage.setText(plain(invoice.getInsuranceCoveragePercent()));
        TextField provider = Forms.text("e.g. AXA Egypt", invoice.getInsuranceProvider());
        Label preview = Ui.label("", "text-secondary", "text-small");
        Runnable update = () -> preview.setText(previewText(invoice, Forms.decimalValue(discount), Forms.decimalValue(coverage)));
        discount.textProperty().addListener((obs, old, t) -> update.run());
        coverage.textProperty().addListener((obs, old, t) -> update.run());
        update.run();
        dialog.body(Forms.field("Discount (%)", discount, "Applied first, to the subtotal."),
                Forms.row(Forms.field("Insurance coverage (%)", coverage), Forms.field("Provider", provider)),
                preview);
        dialog.cancelAction();
        dialog.primaryAction("Apply", () -> {
            BigDecimal d = orZero(Forms.decimalValue(discount));
            BigDecimal c = orZero(Forms.decimalValue(coverage));
            ctx.submit(dialog, () -> ctx.app().hospital().adjustInvoice(invoice.getId(), d, c, provider.getText()),
                    "Invoice updated", inv -> inv.getId() + " total is now " + Money.format(inv.getTotal()),
                    inv -> open(ctx, inv));
        });
        ctx.open(dialog);
    }

    private static String previewText(Invoice invoice, BigDecimal discount, BigDecimal coverage) {
        BigDecimal hundred = BigDecimal.valueOf(100);
        BigDecimal afterDiscount = invoice.getSubtotal().multiply(hundred.subtract(orZero(discount))).divide(hundred);
        BigDecimal patientShare = afterDiscount.multiply(hundred.subtract(orZero(coverage))).divide(hundred);
        return "Patient pays about " + Money.format(Money.normalize(patientShare.max(BigDecimal.ZERO)));
    }

    // ---------------------------------------------------------------- manual invoice

    public static void create(ViewContext ctx) {
        ModalDialog dialog = new ModalDialog("New invoice", "For services billed outside a consultation or the pharmacy.", 680);
        ComboBox<Patient> patient = Forms.combo(ctx.app().patients().all(), p -> p.getFullName() + "  \u00B7  " + p.getId(),
                "Choose patient");
        patient.setMaxWidth(Double.MAX_VALUE);
        TextField title = Forms.text("e.g. Physiotherapy session");
        VBox lineBox = Ui.vbox(8);
        List<LineEditor> editors = new ArrayList<>();
        Label total = Ui.label("", "text-semibold");
        Runnable updateTotal = () -> total.setText(Money.format(editors.stream().map(LineEditor::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
        Runnable addLine = () -> {
            LineEditor editor = new LineEditor(updateTotal);
            editor.remove.setOnAction(e -> {
                editors.remove(editor);
                lineBox.getChildren().remove(editor.node);
                updateTotal.run();
            });
            editors.add(editor);
            lineBox.getChildren().add(editor.node);
        };
        addLine.run();
        Button add = Ui.outline("Add line", Feather.PLUS);
        add.getStyleClass().add("btn-sm");
        add.setOnAction(e -> addLine.run());

        HBox totalRow = Ui.hbox(8, add, Ui.spacer(), Ui.label("Total", "text-muted", "text-small"), total);
        totalRow.setAlignment(Pos.CENTER_LEFT);
        updateTotal.run();
        dialog.body(Forms.field("Patient *", patient), Forms.field("Title *", title),
                Ui.vbox(8, Ui.label("Line items", "field-label"), lineBox), totalRow);
        dialog.cancelAction();
        dialog.primaryAction("Create invoice", () -> {
            if (patient.getValue() == null) {
                dialog.showError("Choose the patient to bill.");
                return;
            }
            List<InvoiceLine> lines = editors.stream().map(LineEditor::toLine).toList();
            ctx.submit(dialog, () -> ctx.app().billing().createManual(patient.getValue().getId(), title.getText(), lines),
                    "Invoice created", inv -> inv.getId() + " for " + Money.format(inv.getTotal()), inv -> open(ctx, inv));
        });
        ctx.open(dialog);
    }

    /** One editable line of a manual invoice. */
    private static final class LineEditor {
        final ComboBox<LineItemType> type = Forms.combo(List.of(LineItemType.values()), LineItemType::label, "Type");
        final TextField description = Forms.text("Description");
        final TextField quantity = Forms.integer("Qty");
        final TextField price = Forms.decimal("Unit price");
        final Button remove = Ui.iconButton(Feather.TRASH_2, "Remove line");
        final HBox node;

        LineEditor(Runnable onChange) {
            type.setValue(LineItemType.OTHER);
            type.setPrefWidth(150);
            quantity.setText("1");
            quantity.setPrefWidth(64);
            price.setPrefWidth(120);
            HBox.setHgrow(description, Priority.ALWAYS);
            quantity.textProperty().addListener((obs, old, t) -> onChange.run());
            price.textProperty().addListener((obs, old, t) -> onChange.run());
            node = Ui.hbox(8, type, description, quantity, price, remove);
            node.setAlignment(Pos.CENTER_LEFT);
        }

        BigDecimal amount() {
            Integer q = Forms.integerValue(quantity);
            BigDecimal p = Forms.decimalValue(price);
            return q == null || p == null ? BigDecimal.ZERO : p.multiply(BigDecimal.valueOf(q));
        }

        InvoiceLine toLine() {
            Integer q = Forms.integerValue(quantity);
            return new InvoiceLine(type.getValue(), description.getText(), q == null ? 0 : q, Forms.decimalValue(price));
        }
    }

    // ---------------------------------------------------------------- helpers

    private static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(10);
        ColumnConstraints grow = new ColumnConstraints();
        grow.setHgrow(Priority.ALWAYS);
        ColumnConstraints amount = new ColumnConstraints();
        amount.setHalignment(HPos.RIGHT);
        grid.getColumnConstraints().addAll(grow, new ColumnConstraints(), new ColumnConstraints(), amount);
        return grid;
    }

    private static Node right(String text, String... styles) {
        Label label = Ui.label(text, styles);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setAlignment(Pos.CENTER_RIGHT);
        return label;
    }

    private static HBox breakdownRow(String label, String value, boolean strong) {
        HBox row = Ui.hbox(10, Ui.label(label, strong ? "text-semibold" : "text-secondary"), Ui.spacer(),
                Ui.label(value, strong ? "text-semibold" : "text-medium"));
        row.getStyleClass().add(strong ? "breakdown-total" : "breakdown-row");
        return row;
    }

    private static String signed(BigDecimal delta) {
        return (delta.signum() < 0 ? "- " : "+ ") + Money.format(delta.abs());
    }

    private static String plain(BigDecimal value) {
        return value == null || value.signum() == 0 ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String patientName(ViewContext ctx, String patientId) {
        return ctx.app().patients().find(patientId).map(Patient::getFullName).orElse(patientId);
    }
}
