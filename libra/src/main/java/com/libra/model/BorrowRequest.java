package com.libra.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** A student's request to borrow a book; an administrator approves or rejects it. */
public class BorrowRequest implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int studentId;
    private final int bookId;
    private final LocalDateTime requestedAt;
    private RequestStatus status = RequestStatus.PENDING;
    private Integer processedBy;
    private LocalDateTime processedAt;
    private String remark = "";

    public BorrowRequest(int id, int studentId, int bookId, LocalDateTime requestedAt) {
        this.id = id;
        this.studentId = studentId;
        this.bookId = bookId;
        this.requestedAt = requestedAt;
    }

    public void resolve(RequestStatus newStatus, Integer adminId, LocalDateTime when, String remark) {
        this.status = newStatus;
        this.processedBy = adminId;
        this.processedAt = when;
        this.remark = remark == null ? "" : remark;
    }

    @Override public int getId() { return id; }
    public int getStudentId() { return studentId; }
    public int getBookId() { return bookId; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public RequestStatus getStatus() { return status; }
    public Integer getProcessedBy() { return processedBy; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public String getRemark() { return remark; }
}
