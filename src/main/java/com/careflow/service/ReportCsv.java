package com.careflow.service;

import com.careflow.enums.AppointmentStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Builds the CSV export of the reports page: a summary, then one section per breakdown. Kept
 * separate from {@link ReportService} so the figures stay reusable and the export format can
 * change on its own.
 */
public final class ReportCsv {

    private ReportCsv() {
    }

    public static String build(ReportService reports, LocalDate from, LocalDate to) {
        StringBuilder csv = new StringBuilder();
        line(csv, "CareFlow report", from + " to " + to);
        csv.append('\n');

        line(csv, "Summary");
        line(csv, "Revenue collected", reports.revenueBetween(from, to));
        line(csv, "Billed", reports.billedBetween(from, to));
        Map<AppointmentStatus, Integer> statuses = reports.statusBreakdown(from, to);
        statuses.forEach((status, count) -> line(csv, "Appointments " + status.label().toLowerCase(), count));
        csv.append('\n');

        line(csv, "Date", "Appointments", "Revenue collected");
        List<ReportService.DailyValue> appointments = reports.appointmentsPerDay(from, to);
        List<ReportService.DailyValue> revenue = reports.revenuePerDay(from, to);
        for (int i = 0; i < appointments.size(); i++) {
            line(csv, appointments.get(i).date(), (long) appointments.get(i).value(),
                    BigDecimal.valueOf(revenue.get(i).value()).setScale(2, RoundingMode.HALF_UP));
        }
        csv.append('\n');

        line(csv, "Department", "Appointments", "Completed", "Cancelled", "Billed");
        reports.departmentStats(from, to).forEach(d ->
                line(csv, d.department(), d.appointments(), d.completed(), d.cancelled(), d.billed()));
        csv.append('\n');

        line(csv, "Doctor", "Department", "Appointments", "Completed", "No-shows", "Completion rate");
        reports.doctorPerformance(from, to).forEach(d -> line(csv, d.doctor(), d.department(), d.appointments(),
                d.completed(), d.noShows(), Math.round(d.completionRate() * 100) + "%"));
        csv.append('\n');

        line(csv, "Medication", "Quantity dispensed", "Value");
        reports.topMedications(from, to, Integer.MAX_VALUE).forEach(m -> line(csv, m.medication(), m.quantity(), m.value()));
        return csv.toString();
    }

    private static void line(StringBuilder csv, Object... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escape(String.valueOf(cells[i])));
        }
        csv.append('\n');
    }

    /** Quotes a cell when it contains a comma, quote or line break (RFC 4180). */
    static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
