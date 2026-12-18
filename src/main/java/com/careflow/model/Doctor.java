package com.careflow.model;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** A doctor's professional profile: department, fees and weekly working schedule. */
public class Doctor implements Identifiable {

    private String id;
    private String fullName;
    private String departmentId;
    private String specialty;
    private String phone;
    private String email;
    private BigDecimal consultationFee;
    private int slotMinutes;
    private List<WorkingHours> schedule = new ArrayList<>();
    private boolean active = true;

    private Doctor() {
        // used by the JSON mapper
    }

    public Doctor(String id, String fullName, String departmentId, String specialty) {
        this.id = id;
        this.fullName = fullName;
        this.departmentId = departmentId;
        this.specialty = specialty;
    }

    /** Working hours on the day of {@code date}, if the doctor works that day. */
    public Optional<WorkingHours> hoursOn(LocalDate date) {
        return hoursOn(date.getDayOfWeek());
    }

    public Optional<WorkingHours> hoursOn(DayOfWeek day) {
        return getSchedule().stream().filter(h -> h.day() == day).findFirst();
    }

    /** Whether {@code [start, end)} on {@code date} falls inside the doctor's working hours. */
    public boolean worksDuring(LocalDate date, LocalTime start, LocalTime end) {
        return hoursOn(date).map(h -> h.covers(start, end)).orElse(false);
    }

    @Override
    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }

    public int getSlotMinutes() {
        return slotMinutes;
    }

    public void setSlotMinutes(int slotMinutes) {
        this.slotMinutes = slotMinutes;
    }

    /** Weekly schedule ordered from Monday to Sunday. */
    public List<WorkingHours> getSchedule() {
        if (schedule == null) {
            return List.of();
        }
        return schedule.stream().sorted(Comparator.comparing(WorkingHours::day)).toList();
    }

    public void setSchedule(List<WorkingHours> schedule) {
        this.schedule = new ArrayList<>(schedule);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getInitials() {
        return Names.initials(fullName);
    }

    @Override
    public String toString() {
        return fullName;
    }
}
