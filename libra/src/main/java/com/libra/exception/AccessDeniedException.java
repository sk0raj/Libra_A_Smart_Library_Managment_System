package com.libra.exception;

/** User lacks the permission needed for an action. */
public class AccessDeniedException extends LibraryException {
    private static final long serialVersionUID = 1L;
    public AccessDeniedException(String message) { super(message); }
}
