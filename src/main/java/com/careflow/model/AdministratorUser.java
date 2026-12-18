package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.EnumSet;
import java.util.Set;

/** Runs the hospital system: users, departments, doctors, settings and reports. */
public final class AdministratorUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.MANAGE_USERS,
            Permission.MANAGE_DEPARTMENTS,
            Permission.MANAGE_DOCTORS,
            Permission.MANAGE_SETTINGS,
            Permission.VIEW_REPORTS,
            Permission.VIEW_PATIENTS,
            Permission.VIEW_APPOINTMENTS,
            Permission.VIEW_QUEUE,
            Permission.VIEW_INVENTORY,
            Permission.VIEW_BILLING);

    public AdministratorUser(String id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.ADMINISTRATOR;
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }
}
