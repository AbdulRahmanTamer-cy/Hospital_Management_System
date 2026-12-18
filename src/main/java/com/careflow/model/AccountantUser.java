package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.EnumSet;
import java.util.Set;

/** Generates invoices, records payments and follows up unpaid balances. */
public final class AccountantUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.VIEW_DASHBOARD,
            Permission.VIEW_PATIENTS,
            Permission.VIEW_BILLING,
            Permission.MANAGE_BILLING,
            Permission.VIEW_REPORTS);

    public AccountantUser(String id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.ACCOUNTANT;
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }
}
