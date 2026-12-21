package com.libra.model;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

public class Student extends User {
    private static final long serialVersionUID = 1L;
    private static final Set<Permission> RIGHTS = EnumSet.of(Permission.REQUEST_BOOKS, Permission.VIEW_OWN_RECORDS);

    private final String studentCode;
    private String department;
    private final LocalDate joinedOn;

    public Student(int id, String username, String fullName, String email, String hash, String salt,
                   String studentCode, String department, LocalDate joinedOn) {
        super(id, username, fullName, email, hash, salt);
        this.studentCode = studentCode;
        this.department = department;
        this.joinedOn = joinedOn;
    }

    @Override public Role getRole() { return Role.STUDENT; }
    @Override public Set<Permission> getPermissions() { return RIGHTS; }
    public String getStudentCode() { return studentCode; }
    public String getDepartment() { return department; }
    public LocalDate getJoinedOn() { return joinedOn; }
}
