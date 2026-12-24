package com.dbu.attendance_managment;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class DepartmentHeadScheduleValidationTest {
    @Test
    public void acceptsEndTimeAfterStartTime() {
        assertNull(DepartmentHeadScheduleValidation.validateTimeRange("09:00", "10:15"));
    }

    @Test
    public void rejectsEqualOrEarlierEndTime() {
        assertEquals("End time must be later than start time.",
                DepartmentHeadScheduleValidation.validateTimeRange("10:00", "10:00"));
        assertEquals("End time must be later than start time.",
                DepartmentHeadScheduleValidation.validateTimeRange("11:00", "10:00"));
    }

    @Test
    public void rejectsMalformedTime() {
        assertEquals("Choose a valid start and end time.",
                DepartmentHeadScheduleValidation.validateTimeRange("9am", "10:00"));
    }
}
