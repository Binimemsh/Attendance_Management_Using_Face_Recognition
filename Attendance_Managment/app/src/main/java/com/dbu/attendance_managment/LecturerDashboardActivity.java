package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.Course;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LecturerDashboardActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private android.widget.TextView tvAssignedCourses;
    private android.widget.TextView tvEnrolledStudents;
    private android.widget.TextView tvTodayClasses;
    private android.widget.TextView tvAttendanceRate;
    private android.widget.TextView tvDashboardError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lecturer_dashboard);

        TokenManager tokenManager = new TokenManager(this);
        String token = "Bearer " + tokenManager.getAccessToken();

        recyclerView = findViewById(R.id.recyclerViewCourses);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        tvAssignedCourses = findViewById(R.id.tvLecturerAssignedCourses);
        tvEnrolledStudents = findViewById(R.id.tvLecturerEnrolledStudents);
        tvTodayClasses = findViewById(R.id.tvLecturerTodayClasses);
        tvAttendanceRate = findViewById(R.id.tvLecturerAttendanceRate);
        tvDashboardError = findViewById(R.id.tvLecturerDashboardError);

        findViewById(R.id.btnLogoutLecturer).setOnClickListener(v -> {
            AuthHelper.logout(this, tokenManager);
        });

        loadDashboard(token);
        ApiService apiService = RetrofitClient.getApiService(this);
        apiService.getLecturerCourses(token).enqueue(new Callback<List<Course>>() {
            @Override
            public void onResponse(Call<List<Course>> call, Response<List<Course>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    CourseAdapter adapter = new CourseAdapter(response.body(), course -> {
                        Intent intent = new Intent(LecturerDashboardActivity.this, AttendanceSessionActivity.class);
                        intent.putExtra("COURSE_CODE", course.getCode());
                        intent.putExtra("COURSE_ID", course.getId());
                        startActivity(intent);
                    });
                    recyclerView.setAdapter(adapter);
                } else {
                    Toast.makeText(LecturerDashboardActivity.this, "Failed to load courses.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Course>> call, Throwable t) {
                Toast.makeText(LecturerDashboardActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
    private void loadDashboard(String token) {
        ApiService api = RetrofitClient.getApiService(this);
        api.getLecturerDashboard(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    tvDashboardError.setText("Unable to load lecturer dashboard.");
                    tvDashboardError.setVisibility(android.view.View.VISIBLE);
                    return;
                }
                Map<String, Object> stats = asMap(response.body().get("statistics"));
                tvAssignedCourses.setText(count(stats.get("total_assigned_courses")));
                tvEnrolledStudents.setText(count(stats.get("total_enrolled_students")));
                tvTodayClasses.setText(count(stats.get("today_classes")));
                Object rate = stats.get("average_attendance_rate");
                tvAttendanceRate.setText(rate == null ? "N/A" : rate + "%");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                tvDashboardError.setText("Network error. Check the server connection.");
                tvDashboardError.setVisibility(android.view.View.VISIBLE);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : Map.of();
    }

    private String text(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private String count(Object value) {
        return value instanceof Number
                ? String.valueOf(((Number) value).longValue())
                : text(value, "0");
    }
}
