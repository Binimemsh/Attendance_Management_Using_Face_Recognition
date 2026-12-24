package com.dbu.attendance_managment.models;

import com.google.gson.annotations.SerializedName;

public class User {
    @SerializedName("id")
    private int id;

    @SerializedName("university_id")
    private String universityId;

    @SerializedName("username")
    private String username;

    @SerializedName("email")
    private String email;

    @SerializedName("first_name")
    private String firstName;

    @SerializedName("last_name")
    private String lastName;

    @SerializedName("role")
    private String role;

    @SerializedName("department_name")
    private String departmentName;

    @SerializedName("program_name")
    private String programName;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("phone_number")
    private String phoneNumber;

    @SerializedName("is_active")
    private boolean isActive;

    @SerializedName("must_change_password")
    private boolean mustChangePassword;

    @SerializedName("student_profile")
    private StudentProfileData studentProfile;

    @SerializedName("lecturer_profile")
    private LecturerProfileData lecturerProfile;

    @SerializedName("department_head_profile")
    private DepartmentHeadProfileData departmentHeadProfile;

    @SerializedName("admin_profile")
    private AdminProfileData adminProfile;

    public int getId() { return id; }
    public String getUniversityId() { return universityId != null ? universityId : username; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() {
        if (firstName != null && !firstName.isEmpty()) {
            return firstName + (lastName != null && !lastName.isEmpty() ? " " + lastName : "");
        }
        return getUniversityId();
    }
    public String getRole() { return role; }
    public String getDepartmentName() {
        if (departmentName != null) return departmentName;
        if (studentProfile != null) return studentProfile.getDepartment();
        if (lecturerProfile != null) return lecturerProfile.getDepartment();
        if (departmentHeadProfile != null) return departmentHeadProfile.getDepartmentName();
        return adminProfile == null ? null : adminProfile.getDepartment();
    }
    public String getProgramName() { return programName; }
    public String getCreatedAt() { return createdAt; }
    public Integer getDepartmentId() {
        if (studentProfile != null) return studentProfile.getDepartmentRecordId();
        if (lecturerProfile != null) return lecturerProfile.getDepartmentRecordId();
        return departmentHeadProfile == null ? null : departmentHeadProfile.getDepartmentId();
    }
    public Integer getProgramId() {
        return studentProfile == null ? null : studentProfile.getProgramId();
    }
    public String getPhoneNumber() { return phoneNumber; }
    public boolean isActive() { return isActive; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public StudentProfileData getStudentProfile() { return studentProfile; }
    public LecturerProfileData getLecturerProfile() { return lecturerProfile; }
    public AdminProfileData getAdminProfile() { return adminProfile; }

    public static class StudentProfileData {
        @SerializedName("student_id")
        private String studentId;
        @SerializedName("department")
        private String department;
        @SerializedName("department_record")
        private Integer departmentRecordId;
        @SerializedName("program")
        private Integer programId;
        @SerializedName("department_name")
        private String departmentName;
        @SerializedName("program_name")
        private String programName;
        @SerializedName("admission_year")
        private int admissionYear;
        @SerializedName("status")
        private String status;

        public String getStudentId() { return studentId; }
        public String getDepartment() { return department; }
        public Integer getDepartmentRecordId() { return departmentRecordId; }
        public Integer getProgramId() { return programId; }
        public String getDepartmentName() { return departmentName; }
        public String getProgramName() { return programName; }
        public int getAdmissionYear() { return admissionYear; }
        public String getStatus() { return status; }
    }

    public static class LecturerProfileData {
        @SerializedName("id")
        private int profileId;
        @SerializedName("staff_id")
        private String staffId;
        @SerializedName("department")
        private String department;
        @SerializedName("department_record")
        private Integer departmentRecordId;
        @SerializedName("department_name")
        private String departmentName;
        @SerializedName("designation")
        private String designation;

        public int getProfileId() { return profileId; }
        public String getStaffId() { return staffId; }
        public String getDepartment() { return department; }
        public Integer getDepartmentRecordId() { return departmentRecordId; }
        public String getDepartmentName() { return departmentName; }
        public String getDesignation() { return designation; }
    }

    public static class DepartmentHeadProfileData {
        @SerializedName("department")
        private Integer departmentId;
        @SerializedName("department_name")
        private String departmentName;

        public Integer getDepartmentId() { return departmentId; }
        public String getDepartmentName() { return departmentName; }
    }

    public static class AdminProfileData {
        @SerializedName("admin_id")
        private String adminId;
        @SerializedName("department")
        private String department;
        @SerializedName("permission_level")
        private String permissionLevel;

        public String getAdminId() { return adminId; }
        public String getDepartment() { return department; }
        public String getPermissionLevel() { return permissionLevel; }
    }
}
