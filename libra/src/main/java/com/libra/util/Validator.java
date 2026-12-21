package com.libra.util;

import com.libra.exception.ValidationException;
import java.util.regex.Pattern;

/** Small input-validation helpers used by the service layer. */
public final class Validator {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,20}$");

    private Validator() { }

    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new ValidationException(field + " must not be empty.");
        return value.trim();
    }

    public static int requirePositive(int value, String field) {
        if (value <= 0) throw new ValidationException(field + " must be greater than zero.");
        return value;
    }

    public static String requireEmail(String email) {
        String e = requireText(email, "Email");
        if (!EMAIL.matcher(e).matches()) throw new ValidationException("Email address is not valid.");
        return e;
    }

    public static String requireUsername(String username) {
        String u = requireText(username, "Username");
        if (!USERNAME.matcher(u).matches())
            throw new ValidationException("Username must be 3-20 letters, digits, dot, dash or underscore.");
        return u;
    }

    public static String requirePassword(String password) {
        if (password == null || password.length() < LibraryConfig.MIN_PASSWORD_LENGTH)
            throw new ValidationException("Password must have at least " + LibraryConfig.MIN_PASSWORD_LENGTH + " characters.");
        return password;
    }
}
