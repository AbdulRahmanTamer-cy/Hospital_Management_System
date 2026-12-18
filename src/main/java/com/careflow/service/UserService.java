package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.enums.Role;
import com.careflow.model.Doctor;
import com.careflow.model.DoctorUser;
import com.careflow.model.User;
import com.careflow.patterns.factory.UserFactory;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.ReadOnlyRepository;
import com.careflow.repository.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/** Administrator management of staff accounts. */
public final class UserService {

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9._]{3,30}$");
    public static final int MIN_PASSWORD_LENGTH = 6;

    private final Repository<User> users;
    private final ReadOnlyRepository<Doctor> doctors;
    private final PasswordHasher hasher;
    private final AccessGuard access;
    private final AuthService auth;
    private final ActivityLog activity;
    private final EventBus events;

    public UserService(Repository<User> users, ReadOnlyRepository<Doctor> doctors, PasswordHasher hasher,
                       AuthService auth, ActivityLog activity, EventBus events) {
        this.users = users;
        this.doctors = doctors;
        this.hasher = hasher;
        this.access = auth;
        this.auth = auth;
        this.activity = activity;
        this.events = events;
    }

    public List<User> all() {
        return users.findAll().stream()
                .sorted(Comparator.comparing(User::getRole).thenComparing(User::getFullName))
                .toList();
    }

    public Result<User> create(Role role, String username, String fullName, String password, String doctorId) {
        access.require(Permission.MANAGE_USERS);
        String name = username == null ? "" : username.trim().toLowerCase();
        Validation v = new Validation()
                .check(role != null, "Choose a role.")
                .check(USERNAME.matcher(name).matches(),
                        "Username must be 3-30 characters: lowercase letters, digits, dots or underscores.")
                .check(!Validation.isBlank(fullName) && fullName.trim().length() >= 2, "Full name is required.")
                .check(password != null && password.length() >= MIN_PASSWORD_LENGTH,
                        "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        if (!name.isEmpty() && !users.findWhere(u -> u.getUsername().equalsIgnoreCase(name)).isEmpty()) {
            v.check(false, "The username \"" + name + "\" is already taken.");
        }
        if (role == Role.DOCTOR) {
            v.check(doctors.existsById(doctorId), "Link the account to an existing doctor profile.");
            boolean linked = users.findAll().stream()
                    .anyMatch(u -> u instanceof DoctorUser d && doctorId != null && doctorId.equals(d.getDoctorId()));
            v.check(!linked, "That doctor already has a login.");
        }
        if (v.hasErrors()) {
            return v.toFailure();
        }

        String id = IdGenerator.next("U-", 1, users.ids(), 3);
        User user = UserFactory.create(role, id, name, fullName.trim(), role == Role.DOCTOR ? doctorId : null);
        PasswordHasher.Hashed hashed = hasher.hash(password);
        user.setPassword(hashed.hash(), hashed.salt());
        users.save(user);
        activity.record(ActivityCategory.SYSTEM, "New " + role.label().toLowerCase() + " account: " + user.getFullName());
        events.publish(EventTopic.USERS, "User created");
        return Result.ok(user);
    }

    public Result<User> setActive(String userId, boolean active) {
        access.require(Permission.MANAGE_USERS);
        User user = users.findById(userId).orElse(null);
        if (user == null) {
            return Result.fail("User not found.");
        }
        if (!active && auth.currentUser().map(u -> u.getId().equals(userId)).orElse(false)) {
            return Result.fail("You cannot deactivate your own account.");
        }
        user.setActive(active);
        users.save(user);
        activity.record(ActivityCategory.SYSTEM, (active ? "Reactivated " : "Deactivated ") + user.getFullName() + "'s account");
        events.publish(EventTopic.USERS, "User updated");
        return Result.ok(user);
    }

    public Result<User> resetPassword(String userId, String newPassword) {
        access.require(Permission.MANAGE_USERS);
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            return Result.fail("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        User user = users.findById(userId).orElse(null);
        if (user == null) {
            return Result.fail("User not found.");
        }
        PasswordHasher.Hashed hashed = hasher.hash(newPassword);
        user.setPassword(hashed.hash(), hashed.salt());
        users.save(user);
        activity.record(ActivityCategory.SYSTEM, "Password reset for " + user.getFullName());
        return Result.ok(user);
    }
}
