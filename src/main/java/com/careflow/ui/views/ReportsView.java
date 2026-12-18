package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.AppointmentStatus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.service.ReportCsv;
import com.careflow.service.ReportService;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.BarChart;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.ProgressLine;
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
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Management reports for a chosen period, with CSV export. */
public final class ReportsView extends View {

    private enum Period {
        LAST_7("Last 7 days"), LAST_14("Last 14 days"), THIS_MONTH("This month"), LAST_30("Last 30 days");

        private final String label;

        Period(String label) {
            this.label = label;
        }
    }

    private static final DateTimeFormatter SHORT_BAR_LABEL = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_BAR_LABEL = DateTimeFormatter.ofPattern("d", Locale.ENGLISH);

    private final Segmented<Period> period = new Segmented<>();
    private final StatCard revenueCard = new StatCard("Revenue collected", Feather.TRENDING_UP, Tone.EMERALD);
    private final StatCard billedCard = new StatCard("Billed", Feather.FILE_TEXT, Tone.BLUE);
    private final StatCard visitsCard = new StatCard("Appointments", Feather.CALENDAR, Tone.VIOLET);
    private final StatCard completionCard = new StatCard("Completion rate", Feather.CHECK_CIRCLE, Tone.AMBER);
    private final BarChart revenueChart = new BarChart(200, "emerald").valueFormat(v -> Formats.compactMoney(BigDecimal.valueOf(v)))
            .emptyMessage("No payments in this period");
    private final BarChart visitsChart = new BarChart(200, "violet").emptyMessage("No appointments in this period");
    private final VBox statusRows = Ui.vbox(12);
    private final Label rangeLabel = Ui.label("", "text-muted", "text-small");
    private DataTable<ReportService.DepartmentStat> departments;
    private DataTable<ReportService.DoctorPerformance> doctors;
    private DataTable<ReportService.MedicationUsage> medications;

    public ReportsView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        for (Period p : Period.values()) {
            period.add(p.label, p);
        }
        period.select(Period.LAST_14);
        period.onSelect(p -> refresh());
        Button export = Ui.outline("Export CSV", Feather.DOWNLOAD);
        export.setOnAction(e -> exportCsv());

        departments = new DataTable<ReportService.DepartmentStat>(new EmptyState(Feather.GRID, "No departments", ""))
                .text("Department", ReportService.DepartmentStat::department, 170)
                .text("Appointments", d -> String.valueOf(d.appointments()), 110)
                .text("Completed", d -> String.valueOf(d.completed()), 100)
                .text("Cancelled", d -> String.valueOf(d.cancelled()), 100)
                .text("Billed", d -> Money.format(d.billed()), 130)
                .compact();
        doctors = new DataTable<ReportService.DoctorPerformance>(new EmptyState(Feather.USERS, "No doctors", ""))
                .node("Doctor", d -> Ui.twoLine(d.doctor(), d.department()), 190)
                .text("Visits", d -> String.valueOf(d.appointments()), 70)
                .text("No-shows", d -> String.valueOf(d.noShows()), 80)
                .node("Completion", d -> completion(d.completionRate()), 170)
                .compact();
        medications = new DataTable<ReportService.MedicationUsage>(new EmptyState(Feather.PACKAGE, "Nothing dispensed",
                "No medication was dispensed in this period."))
                .text("Medication", ReportService.MedicationUsage::medication, 230)
                .text("Quantity", m -> String.valueOf(m.quantity()), 90)
                .text("Value", m -> Money.format(m.value()), 120)
                .compact();

        HBox stats = Ui.hbox(14, revenueCard, billedCard, visitsCard, completionCard);
        stats.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        HBox charts = Ui.hbox(16,
                Ui.grow(Ui.card(Ui.cardHeader("Revenue per day", "Payments received"), revenueChart)),
                Ui.grow(Ui.card(Ui.cardHeader("Appointments per day", "Excluding cancellations"), visitsChart)));
        charts.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        VBox statusCard = Ui.card(Ui.cardHeader("Appointment outcomes", "Share of appointments by final status"), statusRows);
        statusCard.setPrefWidth(380);
        statusCard.setMinWidth(340);
        VBox departmentCard = Ui.flushCard(Ui.cardHeader("Departments", null), departments);
        HBox middle = Ui.hbox(16, statusCard, Ui.grow(departmentCard));
        middle.setAlignment(Pos.TOP_LEFT);

        HBox bottom = Ui.hbox(16, Ui.grow(Ui.flushCard(Ui.cardHeader("Doctor performance", "Completion = completed / closed"), doctors)),
                Ui.grow(Ui.flushCard(Ui.cardHeader("Most dispensed medication", null), medications)));
        bottom.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        bottom.setAlignment(Pos.TOP_LEFT);

        HBox toolbar = Ui.hbox(12, period, rangeLabel);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        refreshOn(EventTopic.BILLING, EventTopic.APPOINTMENTS, EventTopic.PHARMACY);
        refresh();
        return page(Ui.pageHeader("Reports", "How the hospital is doing: revenue, activity and outcomes.", export),
                toolbar, stats, charts, middle, bottom);
    }

    private LocalDate from() {
        LocalDate today = ctx.today();
        return switch (period.selected()) {
            case LAST_7 -> today.minusDays(6);
            case LAST_14 -> today.minusDays(13);
            case THIS_MONTH -> today.withDayOfMonth(1);
            case LAST_30 -> today.minusDays(29);
        };
    }

    @Override
    protected void refresh() {
        LocalDate from = from();
        LocalDate to = ctx.today();
        ReportService reports = ctx.app().reports();
        rangeLabel.setText(Formats.date(from) + "  -  " + Formats.date(to));

        BigDecimal revenue = reports.revenueBetween(from, to);
        BigDecimal billed = reports.billedBetween(from, to);
        Map<AppointmentStatus, Integer> statuses = reports.statusBreakdown(from, to);
        int total = statuses.values().stream().mapToInt(Integer::intValue).sum();
        int completed = statuses.get(AppointmentStatus.COMPLETED);
        int closed = completed + statuses.get(AppointmentStatus.CANCELLED) + statuses.get(AppointmentStatus.NO_SHOW);
        revenueCard.value(Formats.compactMoney(revenue)).sub(Formats.percent(billed.signum() == 0 ? 0
                : revenue.doubleValue() / billed.doubleValue()), "of billed amount");
        billedCard.value(Formats.compactMoney(billed)).sub(Formats.compactMoney(billed.subtract(revenue).max(BigDecimal.ZERO)),
                "not yet collected");
        visitsCard.value(String.valueOf(total)).sub(String.valueOf(statuses.get(AppointmentStatus.NO_SHOW)), "no-shows");
        completionCard.value(Formats.percent(closed == 0 ? 0 : (double) completed / closed))
                .sub(String.valueOf(completed), "completed visits");

        revenueChart.setData(bars(reports.revenuePerDay(from, to)));
        visitsChart.setData(bars(reports.appointmentsPerDay(from, to)));

        statusRows.getChildren().clear();
        for (AppointmentStatus status : AppointmentStatus.values()) {
            int count = statuses.get(status);
            double share = total == 0 ? 0 : (double) count / total;
            HBox top = Ui.hbox(8, StatusBadge.of(status), Ui.spacer(), Ui.label(count + "  \u00B7  " + Formats.percent(share), "text-secondary", "text-small"));
            top.setAlignment(Pos.CENTER_LEFT);
            ProgressLine line = new ProgressLine(share, toneOf(status), 320);
            line.setMaxWidth(Double.MAX_VALUE);
            statusRows.getChildren().add(Ui.vbox(6, top, line));
        }

        departments.setRows(reports.departmentStats(from, to));
        doctors.setRows(reports.doctorPerformance(from, to).stream().filter(d -> d.appointments() > 0).toList());
        medications.setRows(reports.topMedications(from, to, 8));
    }

    private List<BarChart.Bar> bars(List<ReportService.DailyValue> values) {
        DateTimeFormatter format = values.size() <= 7 ? SHORT_BAR_LABEL : DAY_BAR_LABEL;
        return values.stream().map(v -> new BarChart.Bar(v.date().format(format), v.value(), v.date().equals(ctx.today())))
                .toList();
    }

    private static Tone toneOf(AppointmentStatus status) {
        return switch (status) {
            case BOOKED -> Tone.BLUE;
            case CHECKED_IN -> Tone.AMBER;
            case IN_PROGRESS -> Tone.VIOLET;
            case COMPLETED -> Tone.EMERALD;
            case CANCELLED, NO_SHOW -> Tone.ROSE;
        };
    }

    private static Node completion(double rate) {
        HBox box = Ui.hbox(10, new ProgressLine(rate, rate >= 0.8 ? Tone.EMERALD : rate >= 0.5 ? Tone.AMBER : Tone.ROSE, 90),
                Ui.label(Formats.percent(rate), "text-secondary", "text-small"));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void exportCsv() {
        LocalDate from = from();
        LocalDate to = ctx.today();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export report");
        chooser.setInitialFileName("careflow-report-" + from + "-to-" + to + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = chooser.showSaveDialog(statusRows.getScene().getWindow());
        if (file == null) {
            return;
        }
        ctx.attempt(() -> {
            try {
                Files.writeString(file.toPath(), ReportCsv.build(ctx.app().reports(), from, to), StandardCharsets.UTF_8);
                ctx.overlay().success("Report exported", file.getName());
            } catch (IOException e) {
                ctx.overlay().error("Export failed", "Could not write " + file.getName() + ": " + e.getMessage());
            }
            return null;
        });
    }
}
