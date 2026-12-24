package com.dbu.attendance_managment;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;

final class DepartmentHeadScheduleValidation {
    private DepartmentHeadScheduleValidation() {}

    static String validateTimeRange(String start, String end) {
        try {
            LocalTime startTime = LocalTime.parse(start);
            LocalTime endTime = LocalTime.parse(end);
            return endTime.isAfter(startTime) ? null : "End time must be later than start time.";
        } catch (DateTimeParseException exception) {
            return "Choose a valid start and end time.";
        }
    }
}
