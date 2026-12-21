package com.libra.service;

import com.libra.exception.AccessDeniedException;
import com.libra.model.Permission;
import com.libra.model.User;

/** The single place where permissions are checked. Every protected service method calls it first. */
public final class AccessControl {
    private AccessControl() { }

    public static void require(User actor, Permission permission) {
        if (actor == null || !actor.can(permission))
            throw new AccessDeniedException("Permission denied: your account cannot perform this action (" + permission + ").");
    }
}
