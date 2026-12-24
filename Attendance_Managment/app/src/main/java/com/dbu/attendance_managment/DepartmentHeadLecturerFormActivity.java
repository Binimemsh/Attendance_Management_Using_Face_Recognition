package com.dbu.attendance_managment;
import android.os.Bundle;
public class DepartmentHeadLecturerFormActivity extends DepartmentHeadGenericFormActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        getIntent().putExtra("form_type", "lecturer");
        super.onCreate(savedInstanceState);
    }
}
