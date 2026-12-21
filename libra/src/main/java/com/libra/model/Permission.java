package com.libra.model;

/** Fine-grained rights. Each role owns a set of these (role-based access control). */
public enum Permission {
    MANAGE_BOOKS, MANAGE_STUDENTS, PROCESS_REQUESTS, ISSUE_RETURN,
    MANAGE_FINES, VIEW_REPORTS, MANAGE_SYSTEM,
    REQUEST_BOOKS, VIEW_OWN_RECORDS
}
