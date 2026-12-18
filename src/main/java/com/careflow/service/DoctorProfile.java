package com.careflow.service;

import com.careflow.model.WorkingHours;

import java.math.BigDecimal;
import java.util.List;

/** Data entered on the "Add / edit doctor" form. */
public record DoctorProfile(
        String fullName,
        String departmentId,
        String specialty,
        String phone,
        String email,
        BigDecimal consultationFee,
        int slotMinutes,
        List<WorkingHours> schedule) {

    public DoctorProfile {
        schedule = schedule == null ? List.of() : List.copyOf(schedule);
    }
}
