package com.dbu.attendance_managment.models;

import com.google.gson.annotations.SerializedName;

public class AcademicModels {
    public static class StudentDashboard {
        public StudentInfo student;
        public Statistics statistics;
        public java.util.List<TodaySchedule> today_schedule;
        public java.util.List<Object> upcoming_activities;
        public java.util.List<NotificationItem> recent_notifications;

        public static class StudentInfo {
            @SerializedName("university_id") public String universityId;
            @SerializedName("full_name") public String fullName;
            public String department;
            public String program;
            @SerializedName("academic_year") public String academicYear;
            public String semester;
        }

        public static class Statistics {
            @SerializedName("enrolled_courses") public Integer enrolledCourses;
            @SerializedName("overall_attendance") public Double overallAttendance;
            @SerializedName("classes_attended") public Integer classesAttended;
            @SerializedName("classes_missed") public Integer classesMissed;
            @SerializedName("upcoming_assignments") public Integer upcomingAssignments;
            @SerializedName("upcoming_examinations") public Integer upcomingExaminations;
            @SerializedName("pending_attendance_disputes") public Integer pendingAttendanceDisputes;
            @SerializedName("unread_notifications") public Integer unreadNotifications;
        }

        public static class TodaySchedule {
            public int id;
            @SerializedName("course_code") public String courseCode;
            @SerializedName("course_title") public String courseTitle;
            @SerializedName("lecturer_name") public String lecturerName;
            @SerializedName("start_time") public String startTime;
            @SerializedName("end_time") public String endTime;
            public String classroom;
        }

        public static class NotificationItem {
            public int id;
            public String title;
            public String description;
            public String category;
            @SerializedName("is_read") public boolean isRead;
        }
    }
    public static class Department {
        public int id;
        public String name;
        public String code;
        public String description;
        public String status;
    }

    public static class Program {
        public int id;
        public String name;
        public String code;
        public int department;
        @SerializedName("department_name") public String departmentName;
        @SerializedName("degree_level") public String degreeLevel;
        public String status;
    }

    public static class Course {
        public int id;
        public String code;
        public String title;
        @SerializedName("credit_hours") public int creditHours;
        @SerializedName("department") public Integer departmentId;
        @SerializedName("department_name") public String departmentName;
        @SerializedName("program") public Integer programId;
        @SerializedName("program_name") public String programName;
        public String description;
        public String status;
    }

    public static class Classroom {
        public int id;
        public String name;
        public String building;
        public int capacity;
        @SerializedName("room_type") public String roomType;
        @SerializedName("is_available") public boolean isAvailable;
    }

    public static class Schedule {
        public int id;
        public Integer course;
        @SerializedName("course_code") public String courseCode;
        @SerializedName("course_title") public String courseTitle;
        public Integer lecturer;
        @SerializedName("lecturer_name") public String lecturerName;
        public Integer classroom;
        @SerializedName("classroom_label") public String classroomLabel;
        public Integer semester;
        @SerializedName("semester_label") public String semesterLabel;
        @SerializedName("academic_year") public String academicYear;
        @SerializedName("day_of_week") public String dayOfWeek;
        @SerializedName("start_time") public String startTime;
        @SerializedName("end_time") public String endTime;
    }

    public static class LecturerAssignment {
        public int id;
        public Integer lecturer;
        @SerializedName("lecturer_staff_id") public String lecturerStaffId;
        @SerializedName("lecturer_name") public String lecturerName;
        public Integer course;
        @SerializedName("course_code") public String courseCode;
        @SerializedName("course_title") public String courseTitle;
        public Integer semester;
        @SerializedName("semester_label") public String semesterLabel;
        @SerializedName("academic_year") public String academicYear;
        public String status;
    }

    public static class Semester {
        public int id;
        public String name;
        @SerializedName("academic_year") public String academicYear;
        @SerializedName("start_date") public String startDate;
        @SerializedName("end_date") public String endDate;
        public String status;
        @SerializedName("is_current") public boolean isCurrent;
    }
}
