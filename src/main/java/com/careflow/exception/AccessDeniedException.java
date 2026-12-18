package com.careflow.exception;

import com.careflow.enums.Permission;

/**
 * The signed-in user tried to perform an action their role does not allow. The UI hides such
 * actions, so reaching this exception means a guard caught a request that should never happen.
 */
public class AccessDeniedException extends CareFlowException {

    private final Permission permission;

    public AccessDeniedException(Permission permission, String who) {
        super(who + " is not allowed to " + permission.name().toLowerCase().replace('_', ' ') + ".");
        this.permission = permission;
    }

    public Permission getPermission() {
        return permission;
    }
}
