package com.libra.model;

import java.io.Serializable;

/** Penalty created when a book is returned late. Supports partial payment and waiver. */
public class Fine implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int loanId;
    private final int studentId;
    private final int daysLate;
    private final double amount;
    private double paidAmount;
    private FineStatus status = FineStatus.UNPAID;
    private String waiverReason = "";

    public Fine(int id, int loanId, int studentId, int daysLate, double amount) {
        this.id = id;
        this.loanId = loanId;
        this.studentId = studentId;
        this.daysLate = daysLate;
        this.amount = amount;
    }

    public double getBalance() {
        return (status == FineStatus.PAID || status == FineStatus.WAIVED) ? 0 : amount - paidAmount;
    }

    public void addPayment(double value) {
        paidAmount += value;
        status = paidAmount + 0.0001 >= amount ? FineStatus.PAID : FineStatus.PARTIAL;
    }

    public void waive(String reason) { status = FineStatus.WAIVED; waiverReason = reason; }

    @Override public int getId() { return id; }
    public int getLoanId() { return loanId; }
    public int getStudentId() { return studentId; }
    public int getDaysLate() { return daysLate; }
    public double getAmount() { return amount; }
    public double getPaidAmount() { return paidAmount; }
    public FineStatus getStatus() { return status; }
    public String getWaiverReason() { return waiverReason; }
}
