package com.dbu.attendance_managment.auth;

import java.util.regex.Pattern;

public class UniversityIdValidator {
    public static final String UNIVERSITY_ID_PREFIX = "DBU";
    private static final Pattern ID_PATTERN = Pattern.compile("^DBU[A-Za-z0-9_-]{4,20}$");

    public static boolean isValid(String universityId) {
        if (universityId == null) {
            return false;
        }
        String trimmed = universityId.trim();
        return ID_PATTERN.matcher(trimmed).matches();
    }

    public static String getValidationMessage(String universityId) {
        if (universityId == null || universityId.trim().isEmpty()) {
            return "University ID cannot be empty.";
        }
        String trimmed = universityId.trim();
        if (!trimmed.toUpperCase().startsWith(UNIVERSITY_ID_PREFIX)) {
            return "University ID must start with '" + UNIVERSITY_ID_PREFIX + "'.";
        }
        if (trimmed.length() < 7 || trimmed.length() > 24) {
            return "University ID must be between 7 and 24 characters.";
        }
        if (!ID_PATTERN.matcher(trimmed).matches()) {
            return "University ID can only contain letters, numbers, underscores, and hyphens.";
        }
        return null;
    }
}
