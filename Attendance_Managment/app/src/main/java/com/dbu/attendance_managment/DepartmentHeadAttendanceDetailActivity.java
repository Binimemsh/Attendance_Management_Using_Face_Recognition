package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadAttendanceDetailActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_detail);
        TextView title = findViewById(R.id.tvDepartmentDetailTitle);
        TextView content = findViewById(R.id.tvDepartmentDetailContent);
        TextView error = findViewById(R.id.tvDepartmentDetailError);
        ProgressBar progress = findViewById(R.id.pbDepartmentDetail);
        title.setText("Attendance session");
        findViewById(R.id.btnDepartmentDetailBack).setOnClickListener(v -> finish());
        int id = getIntent().getIntExtra("session_id", 0);
        progress.setVisibility(View.VISIBLE);
        String token = "Bearer " + new TokenManager(this).getAccessToken();
        RetrofitClient.getApiService(this).getDepartmentHeadAttendanceSession(token, id).enqueue(
                new Callback<Map<String,Object>>() {
                    @Override public void onResponse(Call<Map<String,Object>> call, Response<Map<String,Object>> response) {
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            error.setText("Unable to load attendance session.");
                            error.setVisibility(View.VISIBLE);
                            return;
                        }
                        Map<String,Object> body = response.body();
                        Map<String,Object> summary = body.get("summary") instanceof Map
                                ? (Map<String,Object>) body.get("summary") : Map.of();
                        StringBuilder details = new StringBuilder(
                                "Course: " + body.get("course_code") + "\n" +
                                "Lecturer: " + body.get("lecturer") + "\n" +
                                "Date: " + body.get("date") + "\n" +
                                "Confirmed: " + body.get("is_confirmed") + "\n\n" +
                                "Present: " + summary.get("PRESENT") + "\n" +
                                "Absent: " + summary.get("ABSENT") + "\n" +
                                "Late: " + summary.get("LATE") + "\n" +
                                "Excused: " + summary.get("EXCUSED") + "\n" +
                                "Attendance: " + (body.get("attendance_percentage") == null
                                        ? "N/A" : body.get("attendance_percentage") + "%")
                        );
                        Object students = body.get("students");
                        if (students instanceof java.util.List) {
                            details.append("\n\nStudents\n");
                            for (Object value : (java.util.List<?>) students) {
                                if (!(value instanceof Map)) continue;
                                Map<String, Object> student = (Map<String, Object>) value;
                                details.append(student.get("name")).append(" - ")
                                        .append(student.get("status")).append('\n');
                            }
                        }
                        content.setText(details.toString());
                    }
                    @Override public void onFailure(Call<Map<String,Object>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        error.setText("Network error.");
                        error.setVisibility(View.VISIBLE);
                    }
                }
        );
    }
}
