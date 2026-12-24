package com.dbu.attendance_managment;

import android.os.Bundle;

public class DepartmentHeadStudentFormActivity extends DepartmentHeadGenericFormActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        getIntent().putExtra("form_type", "student");
        super.onCreate(savedInstanceState);
    }
}
