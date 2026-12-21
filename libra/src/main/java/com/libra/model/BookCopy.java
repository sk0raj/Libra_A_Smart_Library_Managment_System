package com.libra.model;

import com.libra.exception.RuleViolationException;
import java.io.Serializable;

/** One physical copy of a book (with its own barcode). The copy, not the title, is what gets lent out. */
public class BookCopy implements Identifiable, Borrowable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int bookId;
    private final String barcode;
    private CopyStatus status = CopyStatus.AVAILABLE;

    public BookCopy(int id, int bookId, String barcode) {
        this.id = id;
        this.bookId = bookId;
        this.barcode = barcode;
    }

    @Override public boolean isAvailable() { return status == CopyStatus.AVAILABLE; }

    @Override public void checkOut() {
        if (!isAvailable()) throw new RuleViolationException("Copy " + barcode + " is not available (" + status + ").");
        status = CopyStatus.ISSUED;
    }

    @Override public void checkIn() {
        if (status != CopyStatus.ISSUED) throw new RuleViolationException("Copy " + barcode + " is not out on loan.");
        status = CopyStatus.AVAILABLE;
    }

    public void setStatus(CopyStatus status) { this.status = status; }
    @Override public int getId() { return id; }
    public int getBookId() { return bookId; }
    public String getBarcode() { return barcode; }
    public CopyStatus getStatus() { return status; }
}
