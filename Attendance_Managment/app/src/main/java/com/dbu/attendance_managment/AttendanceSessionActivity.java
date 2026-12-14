package com.dbu.attendance_managment;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class AttendanceSessionActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Simple placeholder UI
        TextView textView = new TextView(this);
        String courseCode = getIntent().getStringExtra("COURSE_CODE");
        int courseId = getIntent().getIntExtra("COURSE_ID", -1);
        textView.setText("Starting Session for: " + courseCode + "\n(Camera will go here)");
        textView.setTextSize(20);
        textView.setPadding(32, 32, 32, 32);
        setContentView(textView);
    }
}
