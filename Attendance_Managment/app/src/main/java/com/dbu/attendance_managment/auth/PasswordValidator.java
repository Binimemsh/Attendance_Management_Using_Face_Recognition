package com.dbu.attendance_managment.auth;

import java.util.regex.Pattern;

public class PasswordValidator {
    public static final int MIN_LENGTH = 12;

    private static final Pattern UPPERCASE_PATTERN = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE_PATTERN = Pattern.compile("[a-z]");
    private static final Pattern DIGIT_PATTERN = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL_PATTERN = Pattern.compile("[!@#$%^&*(),.?\":{}|<>_\\-+=~/\\[\\]\\\\`]");

    public static boolean isStrong(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return false;
        }
        return UPPERCASE_PATTERN.matcher(password).find()
                && LOWERCASE_PATTERN.matcher(password).find()
                && DIGIT_PATTERN.matcher(password).find()
                && SPECIAL_PATTERN.matcher(password).find();
    }

    public static String getValidationMessage(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return "Password must be at least " + MIN_LENGTH + " characters long.";
        }
        if (!UPPERCASE_PATTERN.matcher(password).find()) {
            return "Password must contain at least one uppercase letter (A-Z).";
        }
        if (!LOWERCASE_PATTERN.matcher(password).find()) {
            return "Password must contain at least one lowercase letter (a-z).";
        }
        if (!DIGIT_PATTERN.matcher(password).find()) {
            return "Password must contain at least one numeric digit (0-9).";
        }
        if (!SPECIAL_PATTERN.matcher(password).find()) {
            return "Password must contain at least one special character (!@#$%^&*...).";
        }
        return null;
    }
}
