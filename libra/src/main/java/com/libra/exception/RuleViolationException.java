package com.libra.exception;

/** A library rule (limit, availability, fine block) is broken. */
public class RuleViolationException extends LibraryException {
    private static final long serialVersionUID = 1L;
    public RuleViolationException(String message) { super(message); }
}
