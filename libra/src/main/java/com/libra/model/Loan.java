package com.libra.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** One issued copy: who has it, when it is due and when it came back. */
public class Loan implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int studentId;
    private final int bookId;
    private final int copyId;
    private final LocalDate issueDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private int renewals;

    public Loan(int id, int studentId, int bookId, int copyId, LocalDate issueDate, LocalDate dueDate) {
        this.id = id;
        this.studentId = studentId;
        this.bookId = bookId;
        this.copyId = copyId;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
    }

    public boolean isReturned() { return returnDate != null; }
    public boolean isActive() { return returnDate == null; }
    public boolean isOverdue(LocalDate today) { return isActive() && today.isAfter(dueDate); }

    /** Days late: measured up to the return date, or up to {@code asOf} while the book is still out. */
    public int daysLate(LocalDate asOf) {
        LocalDate end = returnDate != null ? returnDate : asOf;
        return (int) Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }

    public void renew(int days) { dueDate = dueDate.plusDays(days); renewals++; }
    public void markReturned(LocalDate date) { returnDate = date; }

    @Override public int getId() { return id; }
    public int getStudentId() { return studentId; }
    public int getBookId() { return bookId; }
    public int getCopyId() { return copyId; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public int getRenewals() { return renewals; }
}
