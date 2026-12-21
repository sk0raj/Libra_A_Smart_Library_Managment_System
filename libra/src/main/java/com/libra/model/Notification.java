package com.libra.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Notification implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int userId;
    private final String message;
    private final LocalDateTime createdAt;
    private boolean read;

    public Notification(int id, int userId, String message, LocalDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.message = message;
        this.createdAt = createdAt;
    }

    public void markRead() { read = true; }
    @Override public int getId() { return id; }
    public int getUserId() { return userId; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
}
