package com.dbu.attendance_managment;

import com.dbu.attendance_managment.admin.DashboardFormatter;
import org.junit.Test;
import static org.junit.Assert.*;

public class DashboardFormatterTest {

    @Test
    public void greeting_morningAfternoonEveningBoundaries() {
        assertEquals("Good morning", DashboardFormatter.getGreetingForHour(0));
        assertEquals("Good morning", DashboardFormatter.getGreetingForHour(11));
        assertEquals("Good afternoon", DashboardFormatter.getGreetingForHour(12));
        assertEquals("Good afternoon", DashboardFormatter.getGreetingForHour(16));
        assertEquals("Good evening", DashboardFormatter.getGreetingForHour(17));
        assertEquals("Good evening", DashboardFormatter.getGreetingForHour(23));
    }

    @Test
    public void extractInitials_handlesFullNameSingleNameAndFallback() {
        assertEquals("AO", DashboardFormatter.extractInitials("Admin Officer", "DBU2026ADMIN1"));
        assertEquals("AK", DashboardFormatter.extractInitials("Abebe Bekele Kebede", "DBU1"));
        assertEquals("AD", DashboardFormatter.extractInitials("Admin", "DBU1"));
        assertEquals("DB", DashboardFormatter.extractInitials("", "DBU2026ADMIN1"));
        assertEquals("AD", DashboardFormatter.extractInitials(null, null));
    }

    @Test
    public void formatAuditAction_humanizesUpperSnakeCase() {
        assertEquals("Account Created", DashboardFormatter.formatAuditAction("ACCOUNT_CREATED"));
        assertEquals("Password Reset By Admin", DashboardFormatter.formatAuditAction("PASSWORD_RESET_BY_ADMIN"));
        assertEquals("Administrative Action", DashboardFormatter.formatAuditAction(null));
    }

    @Test
    public void formatAuditTimestamp_parsesIsoAndHandlesEmpty() {
        String formatted = DashboardFormatter.formatAuditTimestamp("2026-12-13T10:15:30Z");
        assertNotNull(formatted);
        assertFalse(formatted.isEmpty());
        assertNotEquals("Recent", formatted);
        assertEquals("Recent", DashboardFormatter.formatAuditTimestamp(""));
        assertEquals("Recent", DashboardFormatter.formatAuditTimestamp(null));
    }

    @Test
    public void calculatePercentage_safeBoundsAndZeroHandling() {
        assertEquals(0, DashboardFormatter.calculatePercentage(5, 0));
        assertEquals(0, DashboardFormatter.calculatePercentage(-1, 10));
        assertEquals(50, DashboardFormatter.calculatePercentage(5, 10));
        assertEquals(100, DashboardFormatter.calculatePercentage(15, 10));
    }

    @Test
    public void formatPermissionLevel_readable() {
        assertEquals("Super Admin", DashboardFormatter.formatPermissionLevel("SUPER_ADMIN"));
        assertEquals("Administrator", DashboardFormatter.formatPermissionLevel(null));
    }
}
