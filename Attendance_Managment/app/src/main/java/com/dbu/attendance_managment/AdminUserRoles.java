package com.dbu.attendance_managment;

import java.util.ArrayList;
import java.util.List;

public final class AdminUserRoles {
    private static final String[] VALUES = {
            "ADMIN", "DEPARTMENT_HEAD", "LECTURER", "STUDENT"
    };
    private static final String[] LABELS = {
            "Administrator", "Department Head", "Lecturer", "Student"
    };

    private AdminUserRoles() {}

    public static String[] labels() {
        return LABELS.clone();
    }

    public static String backendValue(String label) {
        for (int i = 0; i < LABELS.length; i++) {
            if (LABELS[i].equals(label)) return VALUES[i];
        }
        return null;
    }

    public static String displayLabel(String value) {
        for (int i = 0; i < VALUES.length; i++) {
            if (VALUES[i].equals(value)) return LABELS[i];
        }
        return "Unknown role";
    }

    public static boolean requiresDepartment(String role) {
        return "DEPARTMENT_HEAD".equals(role) || "LECTURER".equals(role)
                || "STUDENT".equals(role);
    }

    public static boolean supportsProgram(String role) {
        return "STUDENT".equals(role);
    }

    public static List<String> filterLabels() {
        List<String> labels = new ArrayList<>();
        labels.add("All roles");
        for (String label : LABELS) labels.add(label);
        return labels;
    }
}
