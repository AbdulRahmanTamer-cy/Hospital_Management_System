package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.EnumSet;
import java.util.Set;

/**
 * Clinician account. It is linked to a {@link Doctor} profile so the doctor only sees their own
 * queue and schedule.
 */
public final class DoctorUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.VIEW_PATIENTS,
            Permission.VIEW_APPOINTMENTS,
            Permission.VIEW_QUEUE,
            Permission.CALL_PATIENTS,
            Permission.VIEW_MEDICAL_RECORDS,
            Permission.CONDUCT_CONSULTATION,
            Permission.VIEW_INVENTORY);

    private String doctorId;

    public DoctorUser(String id, String username, String fullName, String doctorId) {
        super(id, username, fullName);
        this.doctorId = doctorId;
    }

    @Override
    public Role getRole() {
        return Role.DOCTOR;
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    /** Id of the {@link Doctor} profile this account belongs to. */
    public String getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(String doctorId) {
        this.doctorId = doctorId;
    }
}
