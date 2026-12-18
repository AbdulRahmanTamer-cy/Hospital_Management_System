package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.model.ActivityEntry;
import com.careflow.model.Medication;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.service.ReportService;
import com.careflow.ui.Formats;
import com.careflow.ui.Page;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.BarChart;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.ProgressLine;
import com.careflow.ui.components.StatCard;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Overview of today's hospital activity, refreshed live as things happen. */
public final class DashboardView extends View {

    private final VBox banners = Ui.vbox(10);
    private final StatCard waiting = new StatCard("Waiting now", Feather.CLOCK, Tone.BLUE);
    private final StatCard appointments = new StatCard("Today's appointments", Feather.CALENDAR, Tone.EMERALD);
    private final StatCard patients = new StatCard("Registered patients", Feather.USERS, Tone.NEUTRAL);
    private final StatCard revenue = new StatCard("Collected today", Feather.TRENDING_UP, Tone.VIOLET);
    private final BarChart chart = new BarChart(250, "blue").emptyMessage("No appointments in the last 14 days");
    private final HBox chartHeaderRight = Ui.hbox(6);
    private final VBox doctorsList = new VBox();
    private final VBox activityList = new VBox();
    private final VBox glance = Ui.vbox(14);

    public DashboardView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        String hospital = ctx.app().settings().current().getHospitalName();
        Button queueButton = Ui.outline("Open queue", Feather.CLOCK);
        queueButton.setOnAction(e -> ctx.navigator().go(Page.QUEUE));
        queueButton.setVisible(ctx.can(Permission.VIEW_QUEUE));

        HBox stats = Ui.hbox(14, waiting, appointments, patients, revenue);

        VBox chartCard = Ui.card(Ui.cardHeader("Appointments, last 14 days", "Each bar is one day. Today is highlighted.", chartHeaderRight), chart);
        HBox.setHgrow(chartCard, Priority.ALWAYS);
        VBox doctorsCard = Ui.flushCard(Ui.cardHeader("Doctors on duty today", "Booked slots and waiting patients"), doctorsList);
        fixedSide(doctorsCard);

        VBox activityCard = Ui.flushCard(Ui.cardHeader("Recent activity", "Live feed of what is happening across the hospital",
                Ui.label("Live", "text-emerald", "text-small")), activityList);
        HBox.setHgrow(activityCard, Priority.ALWAYS);
        VBox glanceCard = Ui.card(Ui.cardHeader("At a glance", null), glance);
        fixedSide(glanceCard);

        refreshOn(EventTopic.ACTIVITY, EventTopic.QUEUE, EventTopic.APPOINTMENTS, EventTopic.BILLING,
                EventTopic.PHARMACY, EventTopic.STOCK_ALERT, EventTopic.PATIENTS);
        refreshEvery(Duration.seconds(60));
        refresh();

        return page(
                Ui.pageHeader("Overview", Formats.longDate(ctx.today()) + "  \u00B7  Here's what's happening at " + hospital + " today.", queueButton),
                banners,
                stats,
                Ui.hbox(14, chartCard, doctorsCard),
                alignTop(Ui.hbox(14, activityCard, glanceCard)));
    }

    private static void fixedSide(VBox card) {
        card.setMinWidth(380);
        card.setPrefWidth(380);
        card.setMaxWidth(380);
    }

    private static HBox alignTop(HBox row) {
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }

    @Override
    protected void refresh() {
        ReportService.DashboardMetrics m = ctx.app().reports().dashboard();
        LocalDate today = ctx.today();

        waiting.value(String.valueOf(m.waitingCount()))
                .sub(Formats.minutes(Math.round(m.averageWaitMinutes())), "average wait  \u00B7  " + m.inConsultation() + " with a doctor");
        appointments.value(String.valueOf(m.appointmentsToday()))
                .sub(m.completedToday() + " completed", "\u00B7  " + m.remainingToday() + " still to come");
        patients.value(String.format("%,d", m.registeredPatients()))
                .sub("+" + m.newPatientsThisWeek(), "new this week");
        revenue.value(Money.format(m.revenueToday()))
                .sub(Money.format(m.revenueThisMonth()), "this month");

        refreshBanners(m);

        List<ReportService.DailyValue> days = ctx.app().reports().appointmentsPerDay(today.minusDays(13), today);
        List<BarChart.Bar> bars = new ArrayList<>();
        days.forEach(d -> bars.add(new BarChart.Bar(d.date().getDayOfMonth() + "", d.value(), d.date().equals(today))));
        chart.setData(bars);
        int total = (int) days.stream().mapToDouble(ReportService.DailyValue::value).sum();
        chartHeaderRight.getChildren().setAll(Ui.label(String.valueOf(total), "text-semibold"), Ui.label("appointments", "text-muted", "text-small"));

        refreshDoctors();
        refreshActivity();
        refreshGlance(m);
    }

    // ------------------------------------------------------------ banners

    private void refreshBanners(ReportService.DashboardMetrics m) {
        List<AlertBanner> list = new ArrayList<>();
        if (m.urgentWaiting() > 0 && ctx.can(Permission.VIEW_QUEUE)) {
            list.add(new AlertBanner(Tone.ROSE, Feather.ALERT_OCTAGON,
                    m.urgentWaiting() + (m.urgentWaiting() == 1 ? " urgent patient is" : " urgent patients are") + " waiting",
                    "Urgent cases are seen first under the current queue rule (" + ctx.app().queue().currentStrategy().displayName() + ").")
                    .action("Open queue", () -> ctx.navigator().go(Page.QUEUE)));
        }
        if (ctx.doctorId().isPresent()) {
            int mine = ctx.app().queue().waiting(ctx.doctorId().get()).size();
            if (mine > 0) {
                list.add(new AlertBanner(Tone.BLUE, Feather.BELL, mine + (mine == 1 ? " patient is" : " patients are") + " waiting for you",
                        "Call the next patient when you are ready.")
                        .action("Start seeing patients", () -> ctx.navigator().go(Page.CONSULTATION)));
            }
        }
        if (ctx.can(Permission.MANAGE_QUEUE)) {
            int expected = ctx.app().appointments().awaitingCheckIn(ctx.today()).size();
            if (expected > 0) {
                list.add(new AlertBanner(Tone.BLUE, Feather.USER_CHECK, expected + " booked patients have not checked in yet",
                        "Check them in as they arrive so they get a queue token.")
                        .action("Check in", () -> Views.quickCheckIn(ctx)));
            }
        }
        int stockIssues = m.lowStockCount() + m.outOfStockCount();
        if (stockIssues > 0 && ctx.can(Permission.VIEW_INVENTORY)) {
            list.add(new AlertBanner(Tone.AMBER, Feather.PACKAGE, stockIssues + " medications need restocking",
                    m.outOfStockCount() + " out of stock and " + m.lowStockCount() + " running low. Dispensing stops at zero.")
                    .action("Review stock", () -> ctx.navigator().go(Page.PHARMACY)));
        }
        if (m.unpaidInvoices() > 0 && ctx.can(Permission.MANAGE_BILLING)) {
            list.add(new AlertBanner(Tone.AMBER, Feather.CREDIT_CARD, m.unpaidInvoices() + " invoices are awaiting payment",
                    "Outstanding balance " + Money.format(m.outstandingBalance()) + ".")
                    .action("Open billing", () -> ctx.navigator().go(Page.BILLING)));
        }
        banners.getChildren().setAll(list.stream().limit(2).toList());
        banners.setManaged(!list.isEmpty());
        banners.setVisible(!list.isEmpty());
    }

    // ------------------------------------------------------------ doctors

    private void refreshDoctors() {
        List<ReportService.DoctorDay> doctors = ctx.app().reports().doctorsToday();
        doctorsList.getChildren().clear();
        if (doctors.isEmpty()) {
            doctorsList.getChildren().add(new EmptyState(Feather.USERS, "No doctors on duty", "Nobody is scheduled to work today."));
            return;
        }
        for (int i = 0; i < Math.min(doctors.size(), 6); i++) {
            ReportService.DoctorDay day = doctors.get(i);
            int slots = ctx.app().appointments().slots(day.doctor().getId(), ctx.today()).size();
            double fill = slots == 0 ? 0 : (double) day.booked() / slots;
            String load = day.booked() + " booked" + (day.waiting() > 0 ? "  \u00B7  " + day.waiting() + " waiting" : "");
            Label loadLabel = Ui.label(load, "text-small", "text-secondary");
            loadLabel.setMinWidth(Region.USE_PREF_SIZE);
            VBox right = Ui.vbox(6, loadLabel,
                    new ProgressLine(fill, fill > 0.8 ? Tone.AMBER : Tone.BLUE, 110));
            right.setAlignment(Pos.CENTER_RIGHT);
            HBox row = Ui.hbox(12, new Avatar(day.doctor().getFullName(), 32),
                    Ui.grow(Ui.twoLine(day.doctor().getFullName(), day.department() + "  \u00B7  "
                            + Formats.time(day.hours().start()) + "-" + Formats.time(day.hours().end()))),
                    right);
            row.getStyleClass().add("list-row");
            if (i == Math.min(doctors.size(), 6) - 1) {
                row.getStyleClass().add("last");
            }
            doctorsList.getChildren().add(row);
        }
    }

    // ------------------------------------------------------------ activity

    private void refreshActivity() {
        List<ActivityEntry> entries = ctx.app().activity().recent(8);
        activityList.getChildren().clear();
        if (entries.isEmpty()) {
            activityList.getChildren().add(new EmptyState(Feather.ACTIVITY, "No activity yet", "Actions across the hospital will appear here."));
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            ActivityEntry entry = entries.get(i);
            StackPane icon = new StackPane(Icons.of(iconFor(entry.category()), 14, toneFor(entry.category()).iconClass()));
            icon.getStyleClass().add("row-icon");
            VBox text = Ui.vbox(2, Ui.wrapping(entry.message(), "cell-primary"), Ui.label(entry.actor(), "cell-secondary"));
            HBox row = Ui.hbox(12, icon, Ui.grow(text), Ui.label(Formats.ago(entry.timestamp(), ctx.now()), "text-muted", "text-small"));
            row.getStyleClass().add("list-row");
            if (i == entries.size() - 1) {
                row.getStyleClass().add("last");
            }
            activityList.getChildren().add(row);
        }
    }

    static Ikon iconFor(ActivityCategory category) {
        return switch (category) {
            case PATIENT -> Feather.USER_PLUS;
            case APPOINTMENT -> Feather.CALENDAR;
            case QUEUE -> Feather.CLOCK;
            case CLINICAL -> Feather.ACTIVITY;
            case PHARMACY -> Feather.PACKAGE;
            case BILLING -> Feather.CREDIT_CARD;
            case SYSTEM -> Feather.SETTINGS;
        };
    }

    static Tone toneFor(ActivityCategory category) {
        return switch (category) {
            case PATIENT -> Tone.BLUE;
            case APPOINTMENT -> Tone.BLUE;
            case QUEUE -> Tone.AMBER;
            case CLINICAL -> Tone.VIOLET;
            case PHARMACY -> Tone.EMERALD;
            case BILLING -> Tone.VIOLET;
            case SYSTEM -> Tone.NEUTRAL;
        };
    }

    // ------------------------------------------------------------ at a glance

    private void refreshGlance(ReportService.DashboardMetrics m) {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(mini("No-shows today", String.valueOf(m.noShowToday()), Tone.NEUTRAL), 0, 0);
        grid.add(mini("Cancelled today", String.valueOf(m.cancelledToday()), Tone.ROSE), 1, 0);
        grid.add(mini("Outstanding", Formats.compactMoney(m.outstandingBalance()), Tone.AMBER), 0, 1);
        grid.add(mini("Open prescriptions", String.valueOf(m.pendingPrescriptions()), Tone.BLUE), 1, 1);
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        grid.getColumnConstraints().setAll(half, half);

        glance.getChildren().setAll(grid);
        if (ctx.can(Permission.VIEW_INVENTORY)) {
            List<Medication> low = ctx.app().pharmacy().lowStock();
            VBox list = Ui.vbox(8, Ui.label("Stock to reorder", "field-label"));
            if (low.isEmpty()) {
                list.getChildren().add(Ui.label("Everything is well stocked.", "text-muted", "text-small"));
            }
            low.stream().limit(4).forEach(med -> list.getChildren().add(Ui.hbox(8,
                    Ui.grow(Ui.twoLine(med.getName() + " " + med.getStrength(), med.getStockQuantity() + " left  \u00B7  reorder at " + med.getReorderThreshold())),
                    StatusBadge.of(med.getStockStatus()))));
            glance.getChildren().addAll(Ui.divider(), list);
        }
    }

    private static VBox mini(String label, String value, Tone tone) {
        VBox box = Ui.vbox(4, Ui.label(label, "stat-sub"), Ui.label(value, "stat-value-sm"));
        box.getStyleClass().add("mini-stat");
        box.setMaxWidth(Double.MAX_VALUE);
        if (tone != Tone.NEUTRAL) {
            box.getChildren().get(1).getStyleClass().add("text-" + tone.css());
        }
        return box;
    }
}
