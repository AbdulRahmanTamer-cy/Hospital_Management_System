package com.careflow.service;

import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.Permission;
import com.careflow.model.User;
import com.careflow.repository.ReadOnlyRepository;

import java.util.Optional;

/** Signs users in and out and answers permission questions about the signed-in user. */
public final class AuthService implements AccessGuard {

    private final ReadOnlyRepository<User> users;
    private final PasswordHasher hasher;
    private User currentUser;

    public AuthService(ReadOnlyRepository<User> users, PasswordHasher hasher) {
        this.users = users;
        this.hasher = hasher;
    }

    public Result<User> login(String username, String password) {
        if (Validation.isBlank(username) || Validation.isBlank(password)) {
            return Result.fail("Enter your username and password.");
        }
        Optional<User> match = users.findWhere(u -> u.getUsername().equalsIgnoreCase(username.trim()))
                .stream().findFirst();
        // same message for unknown users and wrong passwords, so usernames cannot be probed
        if (match.isEmpty() || !hasher.matches(password, match.get().getPasswordHash(), match.get().getPasswordSalt())) {
            return Result.fail("Incorrect username or password.");
        }
        if (!match.get().isActive()) {
            return Result.fail("This account has been deactivated. Contact an administrator.");
        }
        currentUser = match.get();
        return Result.ok(currentUser);
    }

    public void logout() {
        currentUser = null;
    }

    public Optional<User> currentUser() {
        return Optional.ofNullable(currentUser);
    }

    @Override
    public boolean can(Permission permission) {
        return currentUser != null && currentUser.can(permission);
    }

    @Override
    public String actorName() {
        return currentUser == null ? "System" : currentUser.getFullName();
    }
}
