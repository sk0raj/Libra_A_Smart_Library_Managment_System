package com.libra.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** A place in the waiting queue for a book whose copies are all issued. */
public class Reservation implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int studentId;
    private final int bookId;
    private final LocalDateTime createdAt;
    private ReservationStatus status = ReservationStatus.WAITING;

    public Reservation(int id, int studentId, int bookId, LocalDateTime createdAt) {
        this.id = id;
        this.studentId = studentId;
        this.bookId = bookId;
        this.createdAt = createdAt;
    }

    public void setStatus(ReservationStatus status) { this.status = status; }
    @Override public int getId() { return id; }
    public int getStudentId() { return studentId; }
    public int getBookId() { return bookId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public ReservationStatus getStatus() { return status; }
}
