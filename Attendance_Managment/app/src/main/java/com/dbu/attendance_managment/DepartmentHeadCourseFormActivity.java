package com.dbu.attendance_managment;
import android.os.Bundle;
public class DepartmentHeadCourseFormActivity extends DepartmentHeadGenericFormActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        getIntent().putExtra("form_type", "course");
        super.onCreate(savedInstanceState);
    }
}
