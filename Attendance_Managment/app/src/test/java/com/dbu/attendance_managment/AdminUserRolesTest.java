package com.dbu.attendance_managment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AdminUserRolesTest {
    @Test
    public void displayedRolesMapToBackendValues() {
        assertEquals("ADMIN", AdminUserRoles.backendValue("Administrator"));
        assertEquals("DEPARTMENT_HEAD", AdminUserRoles.backendValue("Department Head"));
        assertEquals("LECTURER", AdminUserRoles.backendValue("Lecturer"));
        assertEquals("STUDENT", AdminUserRoles.backendValue("Student"));
        assertNull(AdminUserRoles.backendValue("ADMIN"));
    }

    @Test
    public void rolePoliciesMatchProfileRelationships() {
        assertFalse(AdminUserRoles.requiresDepartment("ADMIN"));
        assertTrue(AdminUserRoles.requiresDepartment("DEPARTMENT_HEAD"));
        assertTrue(AdminUserRoles.requiresDepartment("LECTURER"));
        assertTrue(AdminUserRoles.requiresDepartment("STUDENT"));
        assertTrue(AdminUserRoles.supportsProgram("STUDENT"));
        assertFalse(AdminUserRoles.supportsProgram("LECTURER"));
    }
}
