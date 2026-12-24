package com.dbu.attendance_managment;

import org.junit.Test;
import static org.junit.Assert.*;
import com.dbu.attendance_managment.models.AuthModels;
import com.dbu.attendance_managment.models.User;
import com.google.gson.Gson;

public class AuthModelTest {

    @Test
    public void testLoginRequestCreation() {
        AuthModels.LoginRequest request = new AuthModels.LoginRequest(
                "DBU2026STUD1",
                "Secret123456!",
                "Pixel7",
                "Android 14"
        );
        assertEquals("DBU2026STUD1", request.getUniversityId());
        assertEquals("Secret123456!", request.getPassword());
        assertEquals("Pixel7", request.getDeviceId());
        assertEquals("Android 14", request.getDeviceName());
    }

    @Test
    public void testUserJsonParsing() {
        String json = "{"
                + "\"id\": 1,"
                + "\"university_id\": \"DBU2026STUD1\","
                + "\"username\": \"DBU2026STUD1\","
                + "\"email\": \"student@dbu.edu.et\","
                + "\"first_name\": \"Dawit\","
                + "\"last_name\": \"Haile\","
                + "\"role\": \"STUDENT\","
                + "\"must_change_password\": false,"
                + "\"student_profile\": {"
                + "    \"student_id\": \"DBU2026STUD1\","
                + "    \"department\": \"Computer Science\","
                + "    \"admission_year\": 2026,"
                + "    \"status\": \"ACTIVE\""
                + "}"
                + "}";

        Gson gson = new Gson();
        User user = gson.fromJson(json, User.class);

        assertNotNull(user);
        assertEquals("DBU2026STUD1", user.getUniversityId());
        assertEquals("Dawit Haile", user.getFullName());
        assertEquals("STUDENT", user.getRole());
        assertFalse(user.isMustChangePassword());
        assertNotNull(user.getStudentProfile());
        assertEquals("Computer Science", user.getStudentProfile().getDepartment());
    }
}
