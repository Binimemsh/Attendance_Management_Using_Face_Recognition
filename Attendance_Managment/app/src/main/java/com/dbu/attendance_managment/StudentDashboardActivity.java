package com.dbu.attendance_managment;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;

public class StudentDashboardActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_dashboard);

        TokenManager tokenManager = new TokenManager(this);

        findViewById(R.id.btnLogoutStudent).setOnClickListener(v -> {
            AuthHelper.logout(this, tokenManager);
        });
    }
}
