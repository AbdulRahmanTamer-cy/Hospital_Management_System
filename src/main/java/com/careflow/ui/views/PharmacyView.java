package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.Permission;
import com.careflow.enums.PrescriptionStatus;
import com.careflow.enums.StockStatus;
import com.careflow.model.DispenseRecord;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.service.PharmacyService;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.ProgressLine;
import com.careflow.ui.components.SearchInput;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatCard;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Prescriptions waiting at the pharmacy, the medication inventory and the dispensing log. */
public final class PharmacyView extends View {

    private enum Tab { PRESCRIPTIONS, INVENTORY, LOG }

    private enum RxFilter { PENDING, ALL }

    private final Segmented<Tab> tabs = new Segmented<>();
    private final Segmented<RxFilter> rxFilter = new Segmented<>();
    private final SearchInput inventorySearch = new SearchInput("Search medication", 280);
    private final StatCard pendingCard = new StatCard("Pending prescriptions", Feather.CLIPBOARD, Tone.BLUE);
    private final StatCard lowCard = new StatCard("Low stock", Feather.ALERT_TRIANGLE, Tone.AMBER);
    private final StatCard outCard = new StatCard("Out of stock", Feather.X_OCTAGON, Tone.ROSE);
    private final StatCard dispensedCard = new StatCard("Dispensed today", Feather.PACKAGE, Tone.EMERALD);
    private final VBox banners = Ui.vbox(10);
    private final StackPane content = new StackPane();
    private DataTable<Prescription> prescriptions;
    private DataTable<Medication> inventory;
    private DataTable<DispenseRecord> log;
    private VBox prescriptionsCard;
    private VBox inventoryCard;
    private VBox logCard;

    public PharmacyView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        tabs.add("Prescriptions", Tab.PRESCRIPTIONS).add("Inventory", Tab.INVENTORY).add("Dispensing log", Tab.LOG)
                .onSelect(t -> showTab());
        rxFilter.add("Waiting", RxFilter.PENDING).add("All", RxFilter.ALL).onSelect(f -> refresh());
        inventorySearch.onChange(text -> refresh());

        prescriptions = new DataTable<Prescription>(new EmptyState(Feather.CHECK_CIRCLE, "All caught up",
                "New prescriptions appear here as soon as a doctor completes a visit."))
                .node("Prescription", p -> Ui.twoLine(p.getId(), Formats.dateTime(p.getCreatedAt())), 150)
                .node("Patient", this::patientCell, 210)
                .text("Doctor", p -> ctx.app().doctors().nameOf(p.getDoctorId()), 160)
                .node("Items", p -> Ui.twoLine(p.getItems().size() + (p.getItems().size() == 1 ? " item" : " items"), itemNames(p)), 240)
                .node("Status", p -> StatusBadge.of(p.getStatus()), 150)
                .actions(this::prescriptionActions, 120)
                .maxRows(12)
                .onOpen(p -> DispenseDialog.open(ctx, p));

        inventory = new DataTable<Medication>(new EmptyState(Feather.PACKAGE, "No medication found", "Try another name."))
                .node("Medication", m -> Ui.twoLine(m.getName(), m.getStrength() + "  \u00B7  " + m.getForm()), 230)
                .node("Stock", this::stockCell, 190)
                .node("Status", m -> StatusBadge.of(m.getStockStatus()), 120)
                .text("Reorder at", m -> String.valueOf(m.getReorderThreshold()), 90)
                .text("Unit price", m -> Money.format(m.getUnitPrice()), 110)
                .actions(this::inventoryActions, 130)
                .maxRows(14);

        log = new DataTable<DispenseRecord>(new EmptyState(Feather.LIST, "Nothing dispensed yet", "Every hand-over is recorded here."))
                .node("When", r -> Ui.twoLine(Formats.time(r.dispensedAt().toLocalTime()), Formats.date(r.dispensedAt().toLocalDate())), 110)
                .node("Patient", r -> Ui.twoLine(patientName(r.patientId()), r.patientId()), 190)
                .node("Medication", r -> Ui.twoLine(r.medicationName(), r.prescriptionId()), 240)
                .text("Qty", r -> String.valueOf(r.quantity()), 60)
                .text("Amount", r -> Money.format(r.lineTotal()), 110)
                .text("By", DispenseRecord::dispensedBy, 150)
                .maxRows(14);

        prescriptionsCard = Ui.flushCard(Ui.cardHeader("Prescriptions", "Review, dispense fully or partially, or reject.", rxFilter),
                prescriptions);
        Button add = Ui.outline("Add medication", Feather.PLUS);
        add.getStyleClass().add("btn-sm");
        add.setOnAction(e -> medicationForm(null));
        add.setVisible(ctx.can(Permission.MANAGE_INVENTORY));
        add.setManaged(add.isVisible());
        inventoryCard = Ui.flushCard(Ui.cardHeader("Inventory", "Stock is reduced automatically when medication is dispensed.",
                inventorySearch, add), inventory);
        logCard = Ui.flushCard(Ui.cardHeader("Dispensing log", "Most recent first."), log);

        HBox stats = Ui.hbox(14, pendingCard, lowCard, outCard, dispensedCard);
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        refreshOn(EventTopic.PHARMACY, EventTopic.PATIENTS);
        refresh();
        showTab();
        return page(Ui.pageHeader("Pharmacy", "Dispense prescriptions and keep the medication stock healthy.", tabs),
                banners, stats, content);
    }

    private void showTab() {
        content.getChildren().setAll(switch (tabs.selected()) {
            case PRESCRIPTIONS -> prescriptionsCard;
            case INVENTORY -> inventoryCard;
            case LOG -> logCard;
        });
    }

    @Override
    protected void refresh() {
        List<Prescription> pending = ctx.app().pharmacy().pending();
        prescriptions.setRows(rxFilter.selected() == RxFilter.PENDING ? pending : ctx.app().pharmacy().allPrescriptions());

        String query = inventorySearch.text() == null ? "" : inventorySearch.text().trim().toLowerCase(Locale.ROOT);
        List<Medication> all = ctx.app().pharmacy().inventory();
        inventory.setRows(all.stream().filter(m -> query.isEmpty() || m.getDisplayName().toLowerCase(Locale.ROOT).contains(query)).toList());

        List<DispenseRecord> history = ctx.app().pharmacy().dispenseHistory();
        log.setRows(history.stream().limit(200).toList());

        long low = all.stream().filter(m -> m.getStockStatus() == StockStatus.LOW_STOCK).count();
        List<Medication> out = all.stream().filter(m -> m.getStockStatus() == StockStatus.OUT_OF_STOCK).toList();
        List<DispenseRecord> today = history.stream().filter(r -> r.dispensedAt().toLocalDate().equals(ctx.today())).toList();
        BigDecimal todayValue = today.stream().map(DispenseRecord::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        long partial = pending.stream().filter(p -> p.getStatus() == PrescriptionStatus.PARTIALLY_DISPENSED).count();

        pendingCard.value(String.valueOf(pending.size())).sub(String.valueOf(partial), "partially dispensed");
        lowCard.value(String.valueOf(low)).sub("at or below reorder level");
        outCard.value(String.valueOf(out.size())).sub(out.isEmpty() ? "everything available" : "cannot be dispensed");
        dispensedCard.value(String.valueOf(today.stream().mapToInt(DispenseRecord::quantity).sum()))
                .sub(Formats.compactMoney(todayValue), "billed");

        banners.getChildren().clear();
        if (!out.isEmpty() && ctx.can(Permission.MANAGE_INVENTORY)) {
            banners.getChildren().add(new AlertBanner(Tone.ROSE, Feather.X_OCTAGON,
                    out.size() + (out.size() == 1 ? " medication is" : " medications are") + " out of stock",
                    out.stream().map(Medication::getName).collect(Collectors.joining(", ")) + ". Restock to dispense them again.")
                    .action("View inventory", () -> tabs.select(Tab.INVENTORY)));
        }
    }

    // ---------------------------------------------------------------- cells

    private Node patientCell(Prescription p) {
        String name = patientName(p.getPatientId());
        return Ui.hbox(10, new Avatar(name), Ui.twoLine(name, p.getPatientId()));
    }

    private String patientName(String patientId) {
        return ctx.app().patients().find(patientId).map(Patient::getFullName).orElse(patientId);
    }

    private static String itemNames(Prescription p) {
        return p.getItems().stream().map(PrescriptionItem::getMedicationName).collect(Collectors.joining(", "));
    }

    private Node prescriptionActions(Prescription p) {
        boolean act = p.getStatus().isOpen() && ctx.can(Permission.DISPENSE_MEDICATION);
        Button open = Ui.button(act ? "Review" : "View", null, act ? "btn-outline" : "btn-ghost", "btn-sm");
        open.setOnAction(e -> DispenseDialog.open(ctx, p));
        return Ui.hbox(4, open);
    }

    private Node stockCell(Medication m) {
        double scale = Math.max(m.getReorderThreshold() * 4.0, 1);
        Tone tone = switch (m.getStockStatus()) {
            case OUT_OF_STOCK -> Tone.ROSE;
            case LOW_STOCK -> Tone.AMBER;
            default -> Tone.EMERALD;
        };
        HBox cell = Ui.hbox(10, Ui.label(String.valueOf(m.getStockQuantity()), "text-medium"),
                new ProgressLine(Math.min(1, m.getStockQuantity() / scale), tone, 110));
        cell.setAlignment(Pos.CENTER_LEFT);
        return cell;
    }

    private Node inventoryActions(Medication m) {
        HBox box = Ui.hbox(4);
        if (ctx.can(Permission.MANAGE_INVENTORY)) {
            Button restock = Ui.button("Restock", null, "btn-outline", "btn-sm");
            restock.setOnAction(e -> restock(m));
            Button edit = Ui.iconButton(Feather.EDIT_2, "Edit medication");
            edit.setOnAction(e -> medicationForm(m));
            box.getChildren().addAll(restock, edit);
        }
        return box;
    }

    // ---------------------------------------------------------------- dialogs

    private void restock(Medication m) {
        ModalDialog dialog = new ModalDialog("Restock " + m.getName(),
                m.getDisplayName() + "  \u00B7  " + m.getStockQuantity() + " in stock, reorder at " + m.getReorderThreshold(), 440);
        TextField quantity = Forms.integer("e.g. 100");
        dialog.body(Forms.field("Units received *", quantity));
        dialog.cancelAction();
        dialog.primaryAction("Add to stock", () -> {
            Integer amount = Forms.integerValue(quantity);
            ctx.submit(dialog, () -> ctx.app().pharmacy().restock(m.getId(), amount == null ? 0 : amount),
                    "Stock updated", med -> med.getName() + " now has " + med.getStockQuantity() + " units", med -> { });
        });
        ctx.open(dialog);
    }

    private void medicationForm(Medication existing) {
        boolean editing = existing != null;
        ModalDialog dialog = new ModalDialog(editing ? "Edit medication" : "Add medication",
                editing ? existing.getDisplayName() : "New items are available to doctors immediately.", 520);
        TextField name = Forms.text("e.g. Amoxicillin", editing ? existing.getName() : "");
        TextField strength = Forms.text("e.g. 500 mg", editing ? existing.getStrength() : "");
        TextField form = Forms.text("e.g. Capsule", editing ? existing.getForm() : "");
        TextField threshold = Forms.integer("e.g. 20");
        TextField price = Forms.decimal("0.00");
        TextField initial = Forms.integer("0");
        if (editing) {
            threshold.setText(String.valueOf(existing.getReorderThreshold()));
            price.setText(existing.getUnitPrice().toPlainString());
        }
        dialog.body(Forms.field("Name *", name),
                Forms.row(Forms.field("Strength *", strength), Forms.field("Form *", form)),
                Forms.row(Forms.field("Reorder at *", threshold), Forms.field("Unit price (" + Money.CURRENCY + ") *", price)));
        if (!editing) {
            dialog.body(Forms.field("Initial stock", initial, "Leave empty to start at zero."));
        }
        dialog.cancelAction();
        dialog.primaryAction(editing ? "Save changes" : "Add medication", () -> {
            Integer reorder = Forms.integerValue(threshold);
            PharmacyService.MedicationDetails details = new PharmacyService.MedicationDetails(name.getText(), form.getText(),
                    strength.getText(), reorder == null ? -1 : reorder, Forms.decimalValue(price));
            if (editing) {
                ctx.submit(dialog, () -> ctx.app().pharmacy().updateMedication(existing.getId(), details),
                        "Medication updated", Medication::getDisplayName, m -> { });
            } else {
                Integer stock = Forms.integerValue(initial);
                ctx.submit(dialog, () -> ctx.app().pharmacy().addMedication(details, stock == null ? 0 : stock),
                        "Medication added", Medication::getDisplayName, m -> { });
            }
        });
        ctx.open(dialog);
    }
}
