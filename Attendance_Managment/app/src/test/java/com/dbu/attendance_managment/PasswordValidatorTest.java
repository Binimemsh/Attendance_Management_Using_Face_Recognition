package com.dbu.attendance_managment;

import org.junit.Test;
import static org.junit.Assert.*;
import com.dbu.attendance_managment.auth.PasswordValidator;

public class PasswordValidatorTest {

    @Test
    public void testStrongPassword_passes() {
        assertTrue(PasswordValidator.isStrong("StrongPassword2026!"));
        assertTrue(PasswordValidator.isStrong("DbuSecurePass#999"));
        assertNull(PasswordValidator.getValidationMessage("StrongPassword2026!"));
    }

    @Test
    public void testPasswordTooShort_fails() {
        // Length 11 < 12
        assertFalse(PasswordValidator.isStrong("Abc1!def23G"));
        assertNotNull(PasswordValidator.getValidationMessage("Abc1!def23G"));
    }

    @Test
    public void testPasswordMissingUppercase_fails() {
        assertFalse(PasswordValidator.isStrong("lowercaseonly123!"));
        assertNotNull(PasswordValidator.getValidationMessage("lowercaseonly123!"));
    }

    @Test
    public void testPasswordMissingLowercase_fails() {
        assertFalse(PasswordValidator.isStrong("UPPERCASEONLY123!"));
        assertNotNull(PasswordValidator.getValidationMessage("UPPERCASEONLY123!"));
    }

    @Test
    public void testPasswordMissingDigit_fails() {
        assertFalse(PasswordValidator.isStrong("NoNumbersHereAtAll!"));
        assertNotNull(PasswordValidator.getValidationMessage("NoNumbersHereAtAll!"));
    }

    @Test
    public void testPasswordMissingSpecialChar_fails() {
        assertFalse(PasswordValidator.isStrong("NoSpecialChars2026"));
        assertNotNull(PasswordValidator.getValidationMessage("NoSpecialChars2026"));
    }

    @Test
    public void testNullOrEmptyPassword_fails() {
        assertFalse(PasswordValidator.isStrong(null));
        assertFalse(PasswordValidator.isStrong(""));
    }
}
