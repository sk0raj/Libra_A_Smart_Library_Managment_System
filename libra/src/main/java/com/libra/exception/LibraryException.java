package com.libra.exception;

/** Base class for every business-rule error raised by the system (unchecked, so services stay readable). */
public class LibraryException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public LibraryException(String message) { super(message); }
}
