package com.careflow.service;

import com.careflow.enums.Permission;
import com.careflow.exception.AccessDeniedException;

/**
 * Permission checks used by every service. Services depend on this small interface instead of the
 * whole authentication service (Interface Segregation + Dependency Inversion).
 */
public interface AccessGuard {

    boolean can(Permission permission);

    /** Display name of whoever is acting, for the activity log. */
    String actorName();

    /** @throws AccessDeniedException if the current user lacks {@code permission} */
    default void require(Permission permission) {
        if (!can(permission)) {
            throw new AccessDeniedException(permission, actorName());
        }
    }
}
