package com.libra.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Payment implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int fineId;
    private final double amount;
    private final String method;
    private final LocalDateTime paidAt;
    private final int receivedBy;

    public Payment(int id, int fineId, double amount, String method, LocalDateTime paidAt, int receivedBy) {
        this.id = id;
        this.fineId = fineId;
        this.amount = amount;
        this.method = method;
        this.paidAt = paidAt;
        this.receivedBy = receivedBy;
    }

    @Override public int getId() { return id; }
    public int getFineId() { return fineId; }
    public double getAmount() { return amount; }
    public String getMethod() { return method; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public int getReceivedBy() { return receivedBy; }
}
