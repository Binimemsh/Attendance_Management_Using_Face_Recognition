package com.dbu.attendance_managment.models;

import com.google.gson.annotations.SerializedName;

public class AcademicModels {
    public static class Department {
        public int id;
        public String name;
        public String code;
        public String description;
        public String status;
    }

    public static class Course {
        public int id;
        public String code;
        public String title;
        @SerializedName("credit_hours") public int creditHours;
        @SerializedName("department_name") public String departmentName;
        public String status;
    }
}
