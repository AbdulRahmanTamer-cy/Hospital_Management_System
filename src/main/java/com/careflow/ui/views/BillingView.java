package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.Permission;
import com.careflow.model.Invoice;
import com.careflow.model.Patient;
import com.careflow.model.Payment;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.SearchInput;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatCard;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** Invoices with their payment state, collection figures and the billing actions. */
public final class BillingView extends View {

    private enum Filter { ALL, OUTSTANDING, PAID }

    private final Segmented<Filter> filter = new Segmented<>();
    private final SearchInput search = new SearchInput("Search invoice, patient or ID", 280);
    private final StatCard outstandingCard = new StatCard("Outstanding", Feather.ALERT_CIRCLE, Tone.AMBER);
    private final StatCard todayCard = new StatCard("Collected today", Feather.DOLLAR_SIGN, Tone.EMERALD);
    private final StatCard monthCard = new StatCard("Collected this month", Feather.TRENDING_UP, Tone.BLUE);
    private final StatCard issuedCard = new StatCard("Invoices this month", Feather.FILE_TEXT, Tone.VIOLET);
    private final Label count = Ui.label("", "card-subtitle");
    private DataTable<Invoice> table;

    public BillingView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        boolean manage = ctx.can(Permission.MANAGE_BILLING);
        Button create = Ui.primary("New invoice", Feather.PLUS);
        create.setOnAction(e -> InvoiceDialogs.create(ctx));
        create.setVisible(manage);
        create.setManaged(manage);

        filter.add("All", Filter.ALL).add("Outstanding", Filter.OUTSTANDING).add("Paid", Filter.PAID).onSelect(f -> refresh());
        search.onChange(text -> refresh());

        table = new DataTable<Invoice>(new EmptyState(Feather.FILE_TEXT, "No invoices", "Nothing matches this filter."))
                .node("Invoice", i -> Ui.twoLine(i.getId(), Formats.dateTime(i.getCreatedAt())), 140)
                .node("Patient", this::patientCell, 210)
                .text("For", Invoice::getTitle, 220)
                .node("Total", i -> amount(i.getTotal(), "text-medium"), 120, Pos.CENTER_RIGHT)
                .node("Balance", i -> amount(i.getBalance(), i.getBalance().signum() > 0 ? "text-amber" : "text-muted"), 120, Pos.CENTER_RIGHT)
                .node("Status", i -> StatusBadge.of(i.getState()), 130)
                .actions(this::actions, 190)
                .maxRows(13)
                .onOpen(i -> InvoiceDialogs.open(ctx, i));

        HBox stats = Ui.hbox(14, outstandingCard, todayCard, monthCard, issuedCard);
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        HBox header = Ui.hbox(10, Ui.vbox(3, Ui.label("Invoices", "card-title"), count), Ui.spacer(), search, filter);
        header.getStyleClass().add("card-header");
        header.setAlignment(Pos.CENTER_LEFT);

        refreshOn(EventTopic.BILLING, EventTopic.PATIENTS);
        refresh();
        return page(Ui.pageHeader("Billing", "Invoices, payments, discounts and insurance coverage.", create),
                stats, Ui.flushCard(header, table));
    }

    @Override
    protected void refresh() {
        List<Invoice> all = ctx.app().billing().all();
        String query = search.text() == null ? "" : search.text().trim().toLowerCase(Locale.ROOT);
        Predicate<Invoice> state = switch (filter.selected()) {
            case ALL -> i -> true;
            case OUTSTANDING -> i -> i.getState() != InvoiceState.PAID;
            case PAID -> i -> i.getState() == InvoiceState.PAID;
        };
        List<Invoice> rows = all.stream().filter(state).filter(i -> matches(i, query)).toList();
        table.setRows(rows);
        count.setText(rows.size() + " of " + all.size() + " invoices");

        LocalDate today = ctx.today();
        LocalDate monthStart = today.withDayOfMonth(1);
        List<Invoice> outstanding = ctx.app().billing().outstanding();
        long partial = outstanding.stream().filter(i -> i.getState() == InvoiceState.PARTIALLY_PAID).count();
        outstandingCard.value(Formats.compactMoney(ctx.app().billing().outstandingTotal()))
                .sub(String.valueOf(outstanding.size()), "unpaid invoices, " + partial + " partially paid");
        List<Payment> todayPayments = all.stream().flatMap(i -> i.getPayments().stream())
                .filter(p -> p.paidAt().toLocalDate().equals(today)).toList();
        todayCard.value(Formats.compactMoney(todayPayments.stream().map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add)))
                .sub(String.valueOf(todayPayments.size()), todayPayments.size() == 1 ? "payment" : "payments");
        monthCard.value(Formats.compactMoney(ctx.app().billing().revenueBetween(monthStart, today)))
                .sub("since " + Formats.shortDate(monthStart));
        List<Invoice> issued = all.stream().filter(i -> !i.getCreatedAt().toLocalDate().isBefore(monthStart)).toList();
        issuedCard.value(String.valueOf(issued.size()))
                .sub(Formats.compactMoney(issued.stream().map(Invoice::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add)), "billed");
    }

    private boolean matches(Invoice invoice, String query) {
        if (query.isEmpty()) {
            return true;
        }
        return invoice.getId().toLowerCase(Locale.ROOT).contains(query)
                || invoice.getPatientId().toLowerCase(Locale.ROOT).contains(query)
                || invoice.getTitle().toLowerCase(Locale.ROOT).contains(query)
                || patientName(invoice).toLowerCase(Locale.ROOT).contains(query);
    }

    private Node patientCell(Invoice invoice) {
        String name = patientName(invoice);
        return Ui.hbox(10, new Avatar(name), Ui.twoLine(name, invoice.getPatientId()));
    }

    private String patientName(Invoice invoice) {
        return ctx.app().patients().find(invoice.getPatientId()).map(Patient::getFullName).orElse(invoice.getPatientId());
    }

    private static Node amount(BigDecimal value, String style) {
        Label label = Ui.label(Money.format(value), style);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setAlignment(Pos.CENTER_RIGHT);
        return label;
    }

    private Node actions(Invoice invoice) {
        HBox box = Ui.hbox(4);
        if (ctx.can(Permission.MANAGE_BILLING) && invoice.getState() != InvoiceState.PAID) {
            Button pay = Ui.button("Record payment", null, "btn-outline", "btn-sm");
            pay.setOnAction(e -> InvoiceDialogs.pay(ctx, invoice));
            box.getChildren().add(pay);
        }
        Button open = Ui.iconButton(Feather.EYE, "View invoice");
        open.setOnAction(e -> InvoiceDialogs.open(ctx, invoice));
        box.getChildren().add(open);
        return box;
    }
}
