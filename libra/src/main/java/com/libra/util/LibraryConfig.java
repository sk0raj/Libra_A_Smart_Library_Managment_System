package com.libra.util;

/** All library policies in one place, so rules are easy to find, explain and change. */
public final class LibraryConfig {
    public static final int LOAN_DAYS = 14;            // normal loan period
    public static final int MAX_ACTIVE_LOANS = 3;      // books a student may hold (or wait for) at once
    public static final int MAX_RENEWALS = 2;          // renewals per loan
    public static final int RENEWAL_DAYS = 7;          // days added by each renewal
    public static final double FINE_PER_DAY = 10.0;    // BDT per overdue day
    public static final double BORROW_BLOCK_FINE = 100.0; // unpaid fines at/above this block new borrowing
    public static final int MAX_FAILED_LOGINS = 5;
    public static final int LOCK_MINUTES = 5;
    public static final int REMINDER_DAYS = 2;         // "due soon" window
    public static final int MIN_PASSWORD_LENGTH = 6;

    private LibraryConfig() { }
}
