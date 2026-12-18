package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.EnumSet;
import java.util.Set;

/** Front desk: registers patients, books appointments and manages the queue. */
public final class ReceptionistUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.VIEW_PATIENTS,
            Permission.MANAGE_PATIENTS,
            Permission.VIEW_APPOINTMENTS,
            Permission.MANAGE_APPOINTMENTS,
            Permission.VIEW_QUEUE,
            Permission.MANAGE_QUEUE);

    public ReceptionistUser(String id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.RECEPTIONIST;
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }
}
