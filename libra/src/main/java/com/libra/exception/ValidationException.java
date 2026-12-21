package com.libra.exception;

/** Invalid or duplicate input data. */
public class ValidationException extends LibraryException {
    private static final long serialVersionUID = 1L;
    public ValidationException(String message) { super(message); }
}
