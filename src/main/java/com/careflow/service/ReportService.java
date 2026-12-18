package com.careflow.service;

import com.careflow.common.Money;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.InvoiceState;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.enums.StockStatus;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Department;
import com.careflow.model.DispenseRecord;
import com.careflow.model.Doctor;
import com.careflow.model.Invoice;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.Payment;
import com.careflow.model.Prescription;
import com.careflow.model.QueueToken;
import com.careflow.model.WorkingHours;
import com.careflow.repository.ReadOnlyRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-only figures for the dashboard and the reports screen. Depends only on
 * {@link ReadOnlyRepository} so it cannot change any data (Interface Segregation).
 */
public final class ReportService {

    private final ReadOnlyRepository<Patient> patients;
    private final ReadOnlyRepository<Doctor> doctors;
    private final ReadOnlyRepository<Department> departments;
    private final ReadOnlyRepository<Appointment> appointments;
    private final ReadOnlyRepository<QueueToken> tokens;
    private final ReadOnlyRepository<Consultation> consultations;
    private final ReadOnlyRepository<Prescription> prescriptions;
    private final ReadOnlyRepository<Medication> medications;
    private final ReadOnlyRepository<DispenseRecord> dispenseRecords;
    private final ReadOnlyRepository<Invoice> invoices;
    private final Clock clock;

    public ReportService(ReadOnlyRepository<Patient> patients, ReadOnlyRepository<Doctor> doctors,
                         ReadOnlyRepository<Department> departments, ReadOnlyRepository<Appointment> appointments,
                         ReadOnlyRepository<QueueToken> tokens, ReadOnlyRepository<Consultation> consultations,
                         ReadOnlyRepository<Prescription> prescriptions, ReadOnlyRepository<Medication> medications,
                         ReadOnlyRepository<DispenseRecord> dispenseRecords, ReadOnlyRepository<Invoice> invoices,
                         Clock clock) {
        this.patients = patients;
        this.doctors = doctors;
        this.departments = departments;
        this.appointments = appointments;
        this.tokens = tokens;
        this.consultations = consultations;
        this.prescriptions = prescriptions;
        this.medications = medications;
        this.dispenseRecords = dispenseRecords;
        this.invoices = invoices;
        this.clock = clock;
    }

    // ------------------------------------------------------------ result types

    public record DashboardMetrics(
            int registeredPatients, int newPatientsThisWeek,
            int appointmentsToday, int completedToday, int cancelledToday, int noShowToday, int remainingToday,
            int waitingCount, int urgentWaiting, double averageWaitMinutes, int inConsultation,
            BigDecimal revenueToday, BigDecimal revenueThisMonth, BigDecimal outstandingBalance, int unpaidInvoices,
            int lowStockCount, int outOfStockCount, int pendingPrescriptions) {
    }

    public record DailyValue(LocalDate date, double value) {
    }

    public record DoctorDay(Doctor doctor, String department, WorkingHours hours, int booked, int completed, int waiting) {
    }

    public record DepartmentStat(String department, int appointments, int completed, int cancelled, BigDecimal billed) {
    }

    public record MedicationUsage(String medication, int quantity, BigDecimal value) {
    }

    public record DoctorPerformance(String doctor, String department, int appointments, int completed, int noShows,
                                    double completionRate) {
    }

    // ------------------------------------------------------------ dashboard

    public DashboardMetrics dashboard() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        List<Patient> allPatients = patients.findAll();
        int newThisWeek = (int) allPatients.stream()
                .filter(p -> !p.getRegisteredAt().toLocalDate().isBefore(weekStart)).count();

        List<Appointment> todays = appointments.findWhere(a -> a.getDate().equals(today));
        Map<AppointmentStatus, Long> byStatus = todays.stream()
                .collect(Collectors.groupingBy(Appointment::getStatus, () -> new EnumMap<>(AppointmentStatus.class), Collectors.counting()));

        List<QueueToken> queueToday = tokens.findWhere(t -> t.getCheckedInAt().toLocalDate().equals(today));
        List<QueueToken> waiting = queueToday.stream().filter(t -> t.getStatus() == QueueStatus.WAITING).toList();
        double averageWait = waiting.stream().mapToLong(t -> t.waitedMinutes(now)).average().orElse(0);

        List<Invoice> allInvoices = invoices.findAll();
        List<Invoice> unpaid = allInvoices.stream().filter(i -> i.getState() != InvoiceState.PAID).toList();
        List<Medication> stock = medications.findAll();

        return new DashboardMetrics(
                allPatients.size(), newThisWeek,
                todays.size(),
                count(byStatus, AppointmentStatus.COMPLETED),
                count(byStatus, AppointmentStatus.CANCELLED),
                count(byStatus, AppointmentStatus.NO_SHOW),
                count(byStatus, AppointmentStatus.BOOKED),
                waiting.size(),
                (int) waiting.stream().filter(t -> t.getPriority() == QueuePriority.URGENT).count(),
                averageWait,
                (int) queueToday.stream().filter(t -> t.getStatus() == QueueStatus.IN_CONSULTATION).count(),
                revenueBetween(allInvoices, today, today),
                revenueBetween(allInvoices, today.withDayOfMonth(1), today),
                Money.normalize(unpaid.stream().map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add)),
                unpaid.size(),
                (int) stock.stream().filter(m -> m.getStockStatus() == StockStatus.LOW_STOCK).count(),
                (int) stock.stream().filter(m -> m.getStockStatus() == StockStatus.OUT_OF_STOCK).count(),
                (int) prescriptions.findAll().stream().filter(p -> p.getStatus().isOpen()).count());
    }

    /** Doctors working today with their booked, completed and waiting counts. */
    public List<DoctorDay> doctorsToday() {
        LocalDate today = LocalDate.now(clock);
        Map<String, String> departmentNames = departmentNames();
        List<Appointment> todays = appointments.findWhere(a -> a.getDate().equals(today));
        List<QueueToken> waiting = tokens.findWhere(t -> t.getStatus() == QueueStatus.WAITING
                && t.getCheckedInAt().toLocalDate().equals(today));
        List<DoctorDay> result = new ArrayList<>();
        for (Doctor doctor : doctors.findAll()) {
            WorkingHours hours = doctor.hoursOn(today).orElse(null);
            if (!doctor.isActive() || hours == null) {
                continue;
            }
            List<Appointment> mine = todays.stream().filter(a -> a.getDoctorId().equals(doctor.getId())).toList();
            result.add(new DoctorDay(doctor, departmentNames.getOrDefault(doctor.getDepartmentId(), "-"), hours,
                    (int) mine.stream().filter(a -> a.getStatus().occupiesSlot()).count(),
                    (int) mine.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count(),
                    (int) waiting.stream().filter(t -> t.getDoctorId().equals(doctor.getId())).count()));
        }
        result.sort(Comparator.comparing((DoctorDay d) -> d.hours().start()).thenComparing(d -> d.doctor().getFullName()));
        return result;
    }

    // ------------------------------------------------------------ time series

    public List<DailyValue> appointmentsPerDay(LocalDate from, LocalDate to) {
        Map<LocalDate, Long> counts = appointments.findAll().stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .collect(Collectors.groupingBy(Appointment::getDate, Collectors.counting()));
        return series(from, to, day -> counts.getOrDefault(day, 0L).doubleValue());
    }

    public List<DailyValue> revenuePerDay(LocalDate from, LocalDate to) {
        Map<LocalDate, BigDecimal> totals = new LinkedHashMap<>();
        invoices.findAll().forEach(i -> i.getPayments().forEach(p ->
                totals.merge(p.paidAt().toLocalDate(), p.amount(), BigDecimal::add)));
        return series(from, to, day -> totals.getOrDefault(day, BigDecimal.ZERO).doubleValue());
    }

    private static List<DailyValue> series(LocalDate from, LocalDate to, Function<LocalDate, Double> valueOf) {
        List<DailyValue> values = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            values.add(new DailyValue(day, valueOf.apply(day)));
        }
        return values;
    }

    // ------------------------------------------------------------ breakdowns

    public Map<AppointmentStatus, Integer> statusBreakdown(LocalDate from, LocalDate to) {
        Map<AppointmentStatus, Integer> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0);
        }
        inRange(from, to).forEach(a -> counts.merge(a.getStatus(), 1, Integer::sum));
        return counts;
    }

    public List<DepartmentStat> departmentStats(LocalDate from, LocalDate to) {
        Map<String, String> departmentOfDoctor = doctors.findAll().stream()
                .collect(Collectors.toMap(Doctor::getId, Doctor::getDepartmentId));
        Map<String, String> departmentOfConsultation = consultations.findAll().stream()
                .collect(Collectors.toMap(Consultation::getId, c -> departmentOfDoctor.getOrDefault(c.getDoctorId(), "")));
        List<Appointment> range = inRange(from, to);
        List<DepartmentStat> stats = new ArrayList<>();
        for (Department department : departments.findAll()) {
            List<Appointment> mine = range.stream()
                    .filter(a -> department.getId().equals(departmentOfDoctor.get(a.getDoctorId()))).toList();
            BigDecimal billed = invoices.findAll().stream()
                    .filter(i -> i.getConsultationId() != null
                            && department.getId().equals(departmentOfConsultation.get(i.getConsultationId())))
                    .filter(i -> !i.getCreatedAt().toLocalDate().isBefore(from) && !i.getCreatedAt().toLocalDate().isAfter(to))
                    .map(Invoice::getTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            stats.add(new DepartmentStat(department.getName(), mine.size(),
                    (int) mine.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count(),
                    (int) mine.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count(),
                    Money.normalize(billed)));
        }
        stats.sort(Comparator.comparing(DepartmentStat::appointments).reversed());
        return stats;
    }

    public List<DoctorPerformance> doctorPerformance(LocalDate from, LocalDate to) {
        Map<String, String> departmentNames = departmentNames();
        List<Appointment> range = inRange(from, to);
        List<DoctorPerformance> rows = new ArrayList<>();
        for (Doctor doctor : doctors.findAll()) {
            List<Appointment> mine = range.stream().filter(a -> a.getDoctorId().equals(doctor.getId())).toList();
            int completed = (int) mine.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
            int noShows = (int) mine.stream().filter(a -> a.getStatus() == AppointmentStatus.NO_SHOW).count();
            int closed = (int) mine.stream().filter(a -> a.getStatus().isFinal()).count();
            rows.add(new DoctorPerformance(doctor.getFullName(), departmentNames.getOrDefault(doctor.getDepartmentId(), "-"),
                    mine.size(), completed, noShows, closed == 0 ? 0 : (double) completed / closed));
        }
        rows.sort(Comparator.comparing(DoctorPerformance::appointments).reversed());
        return rows;
    }

    public List<MedicationUsage> topMedications(LocalDate from, LocalDate to, int limit) {
        Map<String, int[]> quantities = new LinkedHashMap<>();
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        for (DispenseRecord record : dispenseRecords.findAll()) {
            LocalDate day = record.dispensedAt().toLocalDate();
            if (day.isBefore(from) || day.isAfter(to)) {
                continue;
            }
            quantities.computeIfAbsent(record.medicationName(), k -> new int[1])[0] += record.quantity();
            values.merge(record.medicationName(), record.lineTotal(), BigDecimal::add);
        }
        return quantities.entrySet().stream()
                .map(e -> new MedicationUsage(e.getKey(), e.getValue()[0], Money.normalize(values.get(e.getKey()))))
                .sorted(Comparator.comparing(MedicationUsage::quantity).reversed())
                .limit(limit)
                .toList();
    }

    public BigDecimal revenueBetween(LocalDate from, LocalDate to) {
        return revenueBetween(invoices.findAll(), from, to);
    }

    public BigDecimal billedBetween(LocalDate from, LocalDate to) {
        return Money.normalize(invoices.findAll().stream()
                .filter(i -> !i.getCreatedAt().toLocalDate().isBefore(from) && !i.getCreatedAt().toLocalDate().isAfter(to))
                .map(Invoice::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    // ------------------------------------------------------------ helpers

    private List<Appointment> inRange(LocalDate from, LocalDate to) {
        return appointments.findWhere(a -> !a.getDate().isBefore(from) && !a.getDate().isAfter(to));
    }

    private Map<String, String> departmentNames() {
        return departments.findAll().stream().collect(Collectors.toMap(Department::getId, Department::getName));
    }

    private static BigDecimal revenueBetween(List<Invoice> invoices, LocalDate from, LocalDate to) {
        return Money.normalize(invoices.stream()
                .flatMap(i -> i.getPayments().stream())
                .filter(p -> !p.paidAt().toLocalDate().isBefore(from) && !p.paidAt().toLocalDate().isAfter(to))
                .map(Payment::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static int count(Map<AppointmentStatus, Long> byStatus, AppointmentStatus status) {
        return byStatus.getOrDefault(status, 0L).intValue();
    }
}
