package com.libra.model;

import java.util.EnumSet;
import java.util.Set;

public class Admin extends User {
    private static final long serialVersionUID = 1L;
    private static final Set<Permission> RIGHTS = EnumSet.of(
            Permission.MANAGE_BOOKS, Permission.MANAGE_STUDENTS, Permission.PROCESS_REQUESTS,
            Permission.ISSUE_RETURN, Permission.MANAGE_FINES, Permission.VIEW_REPORTS, Permission.MANAGE_SYSTEM);

    public Admin(int id, String username, String fullName, String email, String hash, String salt) {
        super(id, username, fullName, email, hash, salt);
    }

    @Override public Role getRole() { return Role.ADMIN; }
    @Override public Set<Permission> getPermissions() { return RIGHTS; }
}
