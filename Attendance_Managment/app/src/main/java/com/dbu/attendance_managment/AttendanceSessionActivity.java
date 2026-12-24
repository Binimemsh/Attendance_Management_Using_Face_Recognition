package com.dbu.attendance_managment;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class AttendanceSessionActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_attendance_session);
        String courseCode = getIntent().getStringExtra("COURSE_CODE");
        ((TextView) findViewById(R.id.tvAttendanceSessionCourse)).setText(
                courseCode == null || courseCode.trim().isEmpty() ? "Selected course" : courseCode);

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarAttendanceSession);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.btnAttendanceSessionBack).setOnClickListener(v -> finish());
    }
}
