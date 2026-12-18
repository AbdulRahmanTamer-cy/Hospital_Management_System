package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Money;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.WorkingHours;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.ReadOnlyRepository;
import com.careflow.repository.Repository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Adds, edits and deactivates doctors and their working schedules. */
public final class DoctorService {

    public static final List<Integer> SLOT_LENGTHS = List.of(10, 15, 20, 30, 45, 60);

    private final Repository<Doctor> doctors;
    private final ReadOnlyRepository<Department> departments;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;

    public DoctorService(Repository<Doctor> doctors, ReadOnlyRepository<Department> departments,
                         AccessGuard access, ActivityLog activity, EventBus events) {
        this.doctors = doctors;
        this.departments = departments;
        this.access = access;
        this.activity = activity;
        this.events = events;
    }

    public List<Doctor> all() {
        return doctors.findAll().stream().sorted(Comparator.comparing(Doctor::getFullName)).toList();
    }

    public List<Doctor> active() {
        return all().stream().filter(Doctor::isActive).toList();
    }

    public List<Doctor> inDepartment(String departmentId) {
        return active().stream().filter(d -> d.getDepartmentId().equals(departmentId)).toList();
    }

    public Optional<Doctor> find(String id) {
        return doctors.findById(id);
    }

    public String nameOf(String id) {
        return find(id).map(Doctor::getFullName).orElse("Unknown doctor");
    }

    public Result<Doctor> add(DoctorProfile profile) {
        access.require(Permission.MANAGE_DOCTORS);
        Validation v = validate(profile);
        if (v.hasErrors()) {
            return v.toFailure();
        }
        String id = IdGenerator.next("D-", 101, doctors.ids(), 3);
        Doctor doctor = new Doctor(id, profile.fullName().trim(), profile.departmentId(), profile.specialty().trim());
        apply(doctor, profile);
        doctors.save(doctor);
        activity.record(ActivityCategory.SYSTEM, "Added " + doctor.getFullName() + " to the doctor directory");
        events.publish(EventTopic.DIRECTORY, "Doctor added");
        return Result.ok(doctor);
    }

    public Result<Doctor> update(String doctorId, DoctorProfile profile) {
        access.require(Permission.MANAGE_DOCTORS);
        Doctor doctor = doctors.findById(doctorId).orElse(null);
        if (doctor == null) {
            return Result.fail("Doctor not found.");
        }
        Validation v = validate(profile);
        if (v.hasErrors()) {
            return v.toFailure();
        }
        doctor.setFullName(profile.fullName().trim());
        doctor.setDepartmentId(profile.departmentId());
        doctor.setSpecialty(profile.specialty().trim());
        apply(doctor, profile);
        doctors.save(doctor);
        activity.record(ActivityCategory.SYSTEM, "Updated profile of " + doctor.getFullName());
        events.publish(EventTopic.DIRECTORY, "Doctor updated");
        return Result.ok(doctor);
    }

    public Result<Doctor> setActive(String doctorId, boolean active) {
        access.require(Permission.MANAGE_DOCTORS);
        Doctor doctor = doctors.findById(doctorId).orElse(null);
        if (doctor == null) {
            return Result.fail("Doctor not found.");
        }
        doctor.setActive(active);
        doctors.save(doctor);
        activity.record(ActivityCategory.SYSTEM, (active ? "Reactivated " : "Deactivated ") + doctor.getFullName());
        events.publish(EventTopic.DIRECTORY, "Doctor updated");
        return Result.ok(doctor);
    }

    private void apply(Doctor doctor, DoctorProfile profile) {
        doctor.setPhone(profile.phone() == null ? "" : profile.phone().trim());
        doctor.setEmail(profile.email() == null ? "" : profile.email().trim());
        doctor.setConsultationFee(Money.normalize(profile.consultationFee()));
        doctor.setSlotMinutes(profile.slotMinutes());
        doctor.setSchedule(profile.schedule());
    }

    private Validation validate(DoctorProfile profile) {
        Validation v = new Validation();
        v.check(!Validation.isBlank(profile.fullName()) && profile.fullName().trim().length() >= 3, "Doctor name is required.");
        v.check(!Validation.isBlank(profile.specialty()), "Specialty is required.");
        Department department = profile.departmentId() == null ? null : departments.findById(profile.departmentId()).orElse(null);
        v.check(department != null, "Choose a department.");
        v.check(department == null || department.isActive(), "The selected department is closed.");
        v.check(Validation.isBlank(profile.phone()) || PatientValidator.isPhone(profile.phone()), "The phone number is not valid.");
        v.check(profile.consultationFee() != null && profile.consultationFee().compareTo(BigDecimal.ZERO) >= 0,
                "Consultation fee must be zero or more.");
        v.check(SLOT_LENGTHS.contains(profile.slotMinutes()), "Appointment length must be one of " + SLOT_LENGTHS + " minutes.");
        v.check(!profile.schedule().isEmpty(), "Add at least one working day.");
        Set<DayOfWeek> seen = EnumSet.noneOf(DayOfWeek.class);
        for (WorkingHours hours : profile.schedule()) {
            v.check(seen.add(hours.day()), hours.day() + " appears twice in the schedule.");
            v.check(hours.start() != null && hours.end() != null && hours.start().isBefore(hours.end()),
                    "On " + hours.day() + " the start time must be before the end time.");
        }
        return v;
    }
}
