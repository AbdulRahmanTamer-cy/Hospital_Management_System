package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.AppointmentStatus;
import com.careflow.enums.Permission;
import com.careflow.model.Appointment;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.Patient;
import com.careflow.model.WorkingHours;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.ReadOnlyRepository;
import com.careflow.repository.Repository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Booking, rescheduling and cancelling appointments, and the doctor's slot grid.
 *
 * <p>Lifecycle changes are delegated to the appointment's State object, so this service never
 * contains status-transition rules itself.</p>
 */
public final class AppointmentService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM");

    private final Repository<Appointment> appointments;
    private final ReadOnlyRepository<Patient> patients;
    private final ReadOnlyRepository<Doctor> doctors;
    private final ReadOnlyRepository<Department> departments;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;
    private final Clock clock;

    public AppointmentService(Repository<Appointment> appointments, ReadOnlyRepository<Patient> patients,
                              ReadOnlyRepository<Doctor> doctors, ReadOnlyRepository<Department> departments,
                              AccessGuard access, ActivityLog activity, EventBus events, Clock clock) {
        this.appointments = appointments;
        this.patients = patients;
        this.doctors = doctors;
        this.departments = departments;
        this.access = access;
        this.activity = activity;
        this.events = events;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- booking

    public Result<Appointment> book(String patientId, String doctorId, LocalDate date, LocalTime start, String reason) {
        access.require(Permission.MANAGE_APPOINTMENTS);
        Patient patient = patientId == null ? null : patients.findById(patientId).orElse(null);
        if (patient == null) {
            return Result.fail("No patient with ID " + patientId + " exists. Register the patient first.");
        }
        Result<Doctor> doctor = bookableDoctor(doctorId);
        if (doctor.isFailure()) {
            return doctor.castFailure();
        }
        Result<LocalTime> end = checkSlot(doctor.value(), patientId, date, start, null);
        if (end.isFailure()) {
            return end.castFailure();
        }
        String id = IdGenerator.next("APT-", 10001, appointments.ids(), 5);
        Appointment appointment = new Appointment(id, patientId, doctor.value().getId(), date, start, end.value(),
                reason == null || reason.isBlank() ? "Consultation" : reason.trim(), LocalDateTime.now(clock));
        appointments.save(appointment);
        activity.record(ActivityCategory.APPOINTMENT, "Booked " + patient.getFullName() + " with "
                + doctor.value().getFullName() + " on " + date.format(DAY) + " at " + start.format(TIME));
        events.publish(EventTopic.APPOINTMENTS, "Appointment booked");
        return Result.ok(appointment);
    }

    public Result<Appointment> reschedule(String appointmentId, LocalDate newDate, LocalTime newStart) {
        access.require(Permission.MANAGE_APPOINTMENTS);
        Appointment appointment = appointments.findById(appointmentId).orElse(null);
        if (appointment == null) {
            return Result.fail("Appointment not found.");
        }
        if (!appointment.state().canReschedule()) {
            return Result.fail("Only booked appointments can be rescheduled. This one is "
                    + appointment.getStatus().label().toLowerCase() + ".");
        }
        Result<Doctor> doctor = bookableDoctor(appointment.getDoctorId());
        if (doctor.isFailure()) {
            return doctor.castFailure();
        }
        Result<LocalTime> end = checkSlot(doctor.value(), appointment.getPatientId(), newDate, newStart, appointmentId);
        if (end.isFailure()) {
            return end.castFailure();
        }
        appointment.reschedule(newDate, newStart, end.value());
        appointments.save(appointment);
        activity.record(ActivityCategory.APPOINTMENT, "Rescheduled " + appointmentId + " to "
                + newDate.format(DAY) + " at " + newStart.format(TIME));
        events.publish(EventTopic.APPOINTMENTS, "Appointment rescheduled");
        return Result.ok(appointment);
    }

    public Result<Appointment> cancel(String appointmentId, String reason) {
        access.require(Permission.MANAGE_APPOINTMENTS);
        Result<Appointment> result = transition(appointmentId, a -> a.cancel(reason));
        if (result.isOk()) {
            activity.record(ActivityCategory.APPOINTMENT, "Cancelled appointment " + appointmentId
                    + (Validation.isBlank(reason) ? "" : " - " + reason.trim()));
        }
        return result;
    }

    public Result<Appointment> markNoShow(String appointmentId) {
        access.require(Permission.MANAGE_APPOINTMENTS);
        Result<Appointment> result = transition(appointmentId, Appointment::markNoShow);
        if (result.isOk()) {
            activity.record(ActivityCategory.APPOINTMENT, "Marked " + appointmentId + " as no-show");
        }
        return result;
    }

    // ------------------------------------------------- lifecycle (used by the facade)

    public Result<Appointment> checkIn(String appointmentId) {
        access.require(Permission.MANAGE_QUEUE);
        Appointment appointment = appointmentId == null ? null : appointments.findById(appointmentId).orElse(null);
        if (appointment == null) {
            return Result.fail("Appointment not found.");
        }
        AppointmentStatus status = appointment.getStatus();
        if (status == AppointmentStatus.CHECKED_IN || status == AppointmentStatus.IN_PROGRESS) {
            return Result.fail("Appointment " + appointmentId + " is already checked in ("
                    + status.label().toLowerCase() + "). A patient is checked in only once per appointment.");
        }
        if (status != AppointmentStatus.BOOKED) {
            return Result.fail("Only booked appointments can be checked in. Appointment " + appointmentId + " is "
                    + status.label().toLowerCase() + ".");
        }
        if (!appointment.getDate().equals(LocalDate.now(clock))) {
            return Result.fail("Patients can only be checked in on the day of their appointment ("
                    + appointment.getDate().format(DAY) + ").");
        }
        return transition(appointmentId, a -> a.checkIn(LocalDateTime.now(clock)));
    }

    public Result<Appointment> start(String appointmentId) {
        access.require(Permission.CONDUCT_CONSULTATION);
        return transition(appointmentId, Appointment::start);
    }

    public Result<Appointment> complete(String appointmentId) {
        access.require(Permission.CONDUCT_CONSULTATION);
        return transition(appointmentId, a -> a.complete(LocalDateTime.now(clock)));
    }

    /** Marks a patient as no-show when they repeatedly do not answer in the queue. */
    public Result<Appointment> noShowFromQueue(String appointmentId) {
        access.require(Permission.CALL_PATIENTS);
        return transition(appointmentId, Appointment::markNoShow);
    }

    /** Cancels from the queue screen (receptionist) when a waiting patient leaves. */
    public Result<Appointment> cancelFromQueue(String appointmentId, String reason) {
        access.require(Permission.MANAGE_QUEUE);
        return transition(appointmentId, a -> a.cancel(reason));
    }

    private Result<Appointment> transition(String appointmentId, Function<Appointment, Result<Void>> change) {
        Appointment appointment = appointments.findById(appointmentId).orElse(null);
        if (appointment == null) {
            return Result.fail("Appointment not found.");
        }
        Result<Void> changed = change.apply(appointment);
        if (changed.isFailure()) {
            return changed.castFailure();
        }
        appointments.save(appointment);
        events.publish(EventTopic.APPOINTMENTS, "Appointment " + appointment.getStatus().label().toLowerCase());
        return Result.ok(appointment);
    }

    // ---------------------------------------------------------------- queries

    public Optional<Appointment> find(String id) {
        return appointments.findById(id);
    }

    public List<Appointment> onDate(LocalDate date) {
        return sorted(appointments.findWhere(a -> a.getDate().equals(date)));
    }

    public List<Appointment> between(LocalDate from, LocalDate to) {
        return sorted(appointments.findWhere(a -> !a.getDate().isBefore(from) && !a.getDate().isAfter(to)));
    }

    public List<Appointment> forDoctor(String doctorId, LocalDate date) {
        return sorted(appointments.findWhere(a -> a.getDoctorId().equals(doctorId) && a.getDate().equals(date)));
    }

    /** A patient's appointments, newest first. */
    public List<Appointment> forPatient(String patientId) {
        return appointments.findWhere(a -> a.getPatientId().equals(patientId)).stream()
                .sorted(Comparator.comparing(Appointment::startsAt).reversed())
                .toList();
    }

    /** Booked appointments for today that can still be checked in. */
    public List<Appointment> awaitingCheckIn(LocalDate today) {
        return onDate(today).stream().filter(a -> a.getStatus() == AppointmentStatus.BOOKED).toList();
    }

    /** Every slot of the doctor's working day, marking which are taken or already past. */
    public List<TimeSlot> slots(String doctorId, LocalDate date) {
        Doctor doctor = doctors.findById(doctorId).orElse(null);
        if (doctor == null || doctor.getSlotMinutes() <= 0) {
            return List.of();
        }
        Optional<WorkingHours> hours = doctor.hoursOn(date);
        if (hours.isEmpty()) {
            return List.of();
        }
        List<Appointment> taken = forDoctor(doctorId, date).stream()
                .filter(a -> a.getStatus().occupiesSlot()).toList();
        LocalDateTime now = LocalDateTime.now(clock);
        List<TimeSlot> slots = new ArrayList<>();
        LocalTime start = hours.get().start();
        while (!start.plusMinutes(doctor.getSlotMinutes()).isAfter(hours.get().end())) {
            LocalTime end = start.plusMinutes(doctor.getSlotMinutes());
            LocalTime slotStart = start;
            String occupant = taken.stream().filter(a -> a.overlaps(date, slotStart, end))
                    .map(Appointment::getId).findFirst().orElse(null);
            slots.add(new TimeSlot(start, end, occupant, LocalDateTime.of(date, start).isBefore(now)));
            if (end.isBefore(start)) {
                break; // working day crosses midnight; stop rather than loop forever
            }
            start = end;
        }
        return slots;
    }

    // ---------------------------------------------------------------- rules

    private Result<Doctor> bookableDoctor(String doctorId) {
        Doctor doctor = doctorId == null ? null : doctors.findById(doctorId).orElse(null);
        if (doctor == null) {
            return Result.fail("Choose a doctor.");
        }
        if (!doctor.isActive()) {
            return Result.fail(doctor.getFullName() + " is inactive and cannot take new appointments.");
        }
        boolean departmentOpen = departments.findById(doctor.getDepartmentId()).map(Department::isActive).orElse(false);
        if (!departmentOpen) {
            return Result.fail(doctor.getFullName() + "'s department is closed.");
        }
        return Result.ok(doctor);
    }

    /** Validates a requested slot and returns its end time. */
    private Result<LocalTime> checkSlot(Doctor doctor, String patientId, LocalDate date, LocalTime start, String ignoreId) {
        if (date == null || start == null) {
            return Result.fail("Choose a date and a time slot.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (LocalDateTime.of(date, start).isBefore(now)) {
            return Result.fail("Appointments cannot be booked in the past.");
        }
        Optional<WorkingHours> hours = doctor.hoursOn(date);
        if (hours.isEmpty()) {
            return Result.fail(doctor.getFullName() + " does not work on "
                    + date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + "s.");
        }
        LocalTime end = start.plusMinutes(doctor.getSlotMinutes());
        if (!hours.get().covers(start, end)) {
            return Result.fail(start.format(TIME) + " is outside " + doctor.getFullName() + "'s working hours ("
                    + hours.get().start().format(TIME) + "-" + hours.get().end().format(TIME) + ").");
        }
        long offset = Duration.between(hours.get().start(), start).toMinutes();
        if (offset % doctor.getSlotMinutes() != 0) {
            return Result.fail("Appointments with " + doctor.getFullName() + " start every "
                    + doctor.getSlotMinutes() + " minutes. Pick one of the listed slots.");
        }
        boolean doctorBusy = appointments.findAll().stream()
                .anyMatch(a -> !a.getId().equals(ignoreId) && a.getDoctorId().equals(doctor.getId())
                        && a.getStatus().occupiesSlot() && a.overlaps(date, start, end));
        if (doctorBusy) {
            return Result.fail("That slot is already booked. Please choose another time.");
        }
        boolean patientBusy = appointments.findAll().stream()
                .anyMatch(a -> !a.getId().equals(ignoreId) && a.getPatientId().equals(patientId)
                        && a.getStatus().occupiesSlot() && a.overlaps(date, start, end));
        if (patientBusy) {
            return Result.fail("The patient already has another appointment at that time.");
        }
        Optional<Appointment> sameDay = appointments.findAll().stream()
                .filter(a -> !a.getId().equals(ignoreId) && a.getPatientId().equals(patientId)
                        && a.getDoctorId().equals(doctor.getId()) && a.getDate().equals(date)
                        && !a.getStatus().isFinal())
                .findFirst();
        if (sameDay.isPresent()) {
            Appointment existing = sameDay.get();
            return Result.fail("The patient already has an active appointment with " + doctor.getFullName() + " on "
                    + date.format(DAY) + " (" + existing.getId() + " at " + existing.getStartTime().format(TIME) + ", "
                    + existing.getStatus().label().toLowerCase() + "). Reschedule or cancel it instead of booking a second one.");
        }
        return Result.ok(end);
    }

    private static List<Appointment> sorted(List<Appointment> list) {
        return list.stream().sorted(Comparator.comparing(Appointment::startsAt)).toList();
    }
}
