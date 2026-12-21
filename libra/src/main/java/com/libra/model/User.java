package com.libra.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Set;

/** Abstract account. Admin and Student extend it and supply their own role and permissions (polymorphism). */
public abstract class User implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private String username;
    private String fullName;
    private String email;
    private String passwordHash;
    private String salt;
    private boolean active = true;
    private int failedAttempts;
    private LocalDateTime lockedUntil;

    protected User(int id, String username, String fullName, String email, String passwordHash, String salt) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.salt = salt;
    }

    public abstract Role getRole();
    public abstract Set<Permission> getPermissions();

    public boolean can(Permission p) { return getPermissions().contains(p); }
    public boolean isLocked(LocalDateTime now) { return lockedUntil != null && now.isBefore(lockedUntil); }

    @Override public int getId() { return id; }
    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public String getSalt() { return salt; }
    public void setCredentials(String passwordHash, String salt) { this.passwordHash = passwordHash; this.salt = salt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getFailedAttempts() { return failedAttempts; }
    public void setFailedAttempts(int failedAttempts) { this.failedAttempts = failedAttempts; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }
}
