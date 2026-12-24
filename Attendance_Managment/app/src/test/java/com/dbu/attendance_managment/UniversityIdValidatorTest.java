package com.dbu.attendance_managment;

import org.junit.Test;
import static org.junit.Assert.*;
import com.dbu.attendance_managment.auth.UniversityIdValidator;

public class UniversityIdValidatorTest {

    @Test
    public void testValidUniversityIds() {
        assertTrue(UniversityIdValidator.isValid("DBU20260001"));
        assertTrue(UniversityIdValidator.isValid("DBU2026TECH1"));
        assertTrue(UniversityIdValidator.isValid("DBU-CS-2026"));
        assertTrue(UniversityIdValidator.isValid("DBU_STAFF_99"));
        assertTrue(UniversityIdValidator.isValid("DBU1234"));

        assertNull(UniversityIdValidator.getValidationMessage("DBU20260001"));
    }

    @Test
    public void testInvalidUniversityIds_wrongPrefix() {
        assertFalse(UniversityIdValidator.isValid("AAU20260001"));
        assertNotNull(UniversityIdValidator.getValidationMessage("AAU20260001"));
    }

    @Test
    public void testInvalidUniversityIds_tooShort() {
        assertFalse(UniversityIdValidator.isValid("DBU"));
        assertFalse(UniversityIdValidator.isValid("DBU12"));
        assertNotNull(UniversityIdValidator.getValidationMessage("DBU12"));
    }

    @Test
    public void testInvalidUniversityIds_disallowedChars() {
        assertFalse(UniversityIdValidator.isValid("DBU@2026!#"));
        assertFalse(UniversityIdValidator.isValid("DBU 2026 0001"));
    }

    @Test
    public void testInvalidUniversityIds_emptyOrNull() {
        assertFalse(UniversityIdValidator.isValid(""));
        assertFalse(UniversityIdValidator.isValid(null));
        assertNotNull(UniversityIdValidator.getValidationMessage(""));
        assertNotNull(UniversityIdValidator.getValidationMessage(null));
    }
}
