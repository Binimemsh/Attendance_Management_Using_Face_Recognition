package com.dbu.attendance_managment.admin;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Pure Java formatting and presentation helpers for the Administrator Dashboard.
 * Kept free of Android framework dependencies so business/display rules are unit-testable.
 */
public final class DashboardFormatter {

    private DashboardFormatter() {}

    /**
     * Returns an appropriate time-of-day greeting for the given 24-hour clock hour (0-23).
     */
    public static String getGreetingForHour(int hourOfDay) {
        if (hourOfDay < 12) {
            return "Good morning";
        } else if (hourOfDay < 17) {
            return "Good afternoon";
        } else {
            return "Good evening";
        }
    }

    /**
     * Returns the time-based greeting for the current local clock.
     */
    public static String getCurrentGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return getGreetingForHour(hour);
    }

    /**
     * Extracts up to 2 uppercase initials from a user's full name or falls back to University ID.
     */
    public static String extractInitials(String fullName, String fallbackId) {
        if (fullName != null) {
            String trimmed = fullName.trim();
            if (!trimmed.isEmpty()) {
                String[] parts = trimmed.split("\\s+");
                if (parts.length >= 2) {
                    return ("" + Character.toUpperCase(parts[0].charAt(0))
                            + Character.toUpperCase(parts[parts.length - 1].charAt(0)));
                } else {
                    return trimmed.length() >= 2
                            ? trimmed.substring(0, 2).toUpperCase(Locale.US)
                            : trimmed.substring(0, 1).toUpperCase(Locale.US);
                }
            }
        }
        if (fallbackId != null && !fallbackId.trim().isEmpty()) {
            String id = fallbackId.trim();
            return id.length() >= 2
                    ? id.substring(0, 2).toUpperCase(Locale.US)
                    : id.substring(0, 1).toUpperCase(Locale.US);
        }
        return "AD";
    }

    /**
     * Converts backend audit action codes (e.g., "DEPARTMENT_CREATED") into readable labels.
     */
    public static String formatAuditAction(String rawAction) {
        if (rawAction == null || rawAction.trim().isEmpty()) {
            return "Administrative Action";
        }
        String[] words = rawAction.trim().toLowerCase(Locale.US).split("_+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.length() > 0 ? sb.toString() : "Administrative Action";
    }

    /**
     * Formats an ISO-8601 timestamp from Django REST Framework into a clean mobile display string.
     */
    public static String formatAuditTimestamp(String isoTimestamp) {
        if (isoTimestamp == null || isoTimestamp.trim().isEmpty()) {
            return "Recent";
        }
        String cleaned = isoTimestamp.trim();
        // Strip fractional seconds before timezone if present (e.g. 2026-12-13T10:15:30.123456Z)
        cleaned = cleaned.replaceAll("\\.\\d+", "");

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd HH:mm:ss"
        };

        for (String pattern : patterns) {
            try {
                SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
                if (pattern.endsWith("'Z'")) {
                    parser.setTimeZone(TimeZone.getTimeZone("UTC"));
                }
                Date parsed = parser.parse(cleaned);
                if (parsed != null) {
                    SimpleDateFormat out = new SimpleDateFormat("MMM d, HH:mm", Locale.US);
                    return out.format(parsed);
                }
            } catch (ParseException ignored) {
            }
        }
        return cleaned.length() > 16 ? cleaned.substring(0, 16).replace('T', ' ') : cleaned;
    }

    /**
     * Computes integer percentage (0..100) safely without division-by-zero.
     */
    public static int calculatePercentage(int part, int total) {
        if (total <= 0 || part <= 0) {
            return 0;
        }
        if (part >= total) {
            return 100;
        }
        return Math.round((part * 100f) / total);
    }

    /**
     * Formats a permission level enum (e.g. SUPER_ADMIN) for display.
     */
    public static String formatPermissionLevel(String permissionLevel) {
        if (permissionLevel == null || permissionLevel.trim().isEmpty()) {
            return "Administrator";
        }
        return formatAuditAction(permissionLevel);
    }
}
