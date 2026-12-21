package com.libra.exception;

/** Wrong credentials, locked or disabled account. */
public class AuthenticationException extends LibraryException {
    private static final long serialVersionUID = 1L;
    public AuthenticationException(String message) { super(message); }
}
