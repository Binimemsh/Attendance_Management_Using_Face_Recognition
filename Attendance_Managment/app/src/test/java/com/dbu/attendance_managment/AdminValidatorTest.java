package com.dbu.attendance_managment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.dbu.attendance_managment.auth.AdminValidator;
import org.junit.Test;

public class AdminValidatorTest {
    @Test
    public void classroomCapacityMustBePositive() {
        assertTrue(AdminValidator.isValidCapacity("60"));
        assertFalse(AdminValidator.isValidCapacity("0"));
        assertFalse(AdminValidator.isValidCapacity("many"));
    }

    @Test
    public void courseCreditsMustBeReasonable() {
        assertTrue(AdminValidator.isValidCreditHours("3"));
        assertFalse(AdminValidator.isValidCreditHours("31"));
        assertFalse(AdminValidator.isValidCreditHours(""));
    }

    @Test
    public void searchLengthIsBounded() {
        assertTrue(AdminValidator.isValidSearch(""));
        assertFalse(AdminValidator.isValidSearch("x".repeat(101)));
    }
}
