package com.dbu.attendance_managment.auth;

public class AdminValidator {
    public static boolean isValidCapacity(String value) {
        try {
            int capacity = Integer.parseInt(value);
            return capacity > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isValidCreditHours(String value) {
        try {
            int credits = Integer.parseInt(value);
            return credits >= 1 && credits <= 30;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isValidSearch(String value) {
        return value == null || value.trim().length() <= 100;
    }
}
