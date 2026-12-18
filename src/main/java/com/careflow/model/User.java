package com.careflow.model;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;

import java.util.Set;

/**
 * A person who can sign in to CareFlow.
 *
 * <p>Each role is a subclass that declares its own permissions. Any {@code User} can be used
 * wherever a {@code User} is expected (Liskov Substitution): access checks only ever call
 * {@link #can(Permission)}.</p>
 *
 * <p>Instances are created through {@code UserFactory}.</p>
 */
public abstract class User implements Identifiable {

    private String id;
    private String username;
    private String fullName;
    private String passwordHash;
    private String passwordSalt;
    private boolean active = true;

    protected User(String id, String username, String fullName) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
    }

    /** The role this account belongs to. */
    public abstract Role getRole();

    /** Actions this account's role is allowed to perform. */
    public abstract Set<Permission> getPermissions();

    /** Whether the user may perform {@code permission}. Deactivated accounts can do nothing. */
    public boolean can(Permission permission) {
        return active && getPermissions().contains(permission);
    }

    @Override
    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public void setPassword(String hash, String salt) {
        this.passwordHash = hash;
        this.passwordSalt = salt;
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
}
