package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.EnumSet;
import java.util.Set;

/** Reviews prescriptions, dispenses medication and manages inventory. */
public final class PharmacistUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.VIEW_PATIENTS,
            Permission.VIEW_INVENTORY,
            Permission.DISPENSE_MEDICATION,
            Permission.MANAGE_INVENTORY);

    public PharmacistUser(String id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.PHARMACIST;
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }
}
