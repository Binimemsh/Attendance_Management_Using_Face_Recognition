package com.dbu.attendance_managment.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class AdminModels {
    public static class DashboardStats {
        @SerializedName("total_students") public int totalStudents;
        @SerializedName("total_lecturers") public int totalLecturers;
        @SerializedName("total_admins") public int totalAdmins;
        @SerializedName("total_departments") public int totalDepartments;
        @SerializedName("total_programs") public int totalPrograms;
        @SerializedName("total_courses") public int totalCourses;
        @SerializedName("total_classrooms") public int totalClassrooms;
        @SerializedName("active_accounts") public int activeAccounts;
        @SerializedName("inactive_accounts") public int inactiveAccounts;
        @SerializedName("recent_accounts_7d") public int recentAccounts7d;
        @SerializedName("recent_audit_logs") public List<AuditLog> recentAuditLogs;
    }

    public static class AuditLog {
        public int id;
        public String actor_id;
        public String actor_name;
        public String action;
        public String target_model;
        public String target_id;
        public String target_repr;
        public String timestamp;
    }

    public static class UserPage {
        public int count;
        public int page;
        public int page_size;
        public List<User> results;
    }
}
