package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadDashboardActivity extends AppCompatActivity {
    private TextView tvDepartmentName;
    private TextView tvStudents;
    private TextView tvLecturers;
    private TextView tvCourses;
    private TextView tvPrograms;
    private TextView tvTodayClasses;
    private TextView tvAttendanceRate;
    private TextView tvError;
    private View progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_dashboard);

        TokenManager tokenManager = new TokenManager(this);
        tvDepartmentName = findViewById(R.id.tvDepartmentName);
        tvStudents = findViewById(R.id.tvDepartmentStudents);
        tvLecturers = findViewById(R.id.tvDepartmentLecturers);
        tvCourses = findViewById(R.id.tvDepartmentCourses);
        tvPrograms = findViewById(R.id.tvDepartmentPrograms);
        tvTodayClasses = findViewById(R.id.tvDepartmentTodayClasses);
        tvAttendanceRate = findViewById(R.id.tvDepartmentAttendanceRate);
        tvError = findViewById(R.id.tvDepartmentError);
        progress = findViewById(R.id.departmentProgress);

        findViewById(R.id.btnLogoutDepartmentHead).setOnClickListener(
                v -> AuthHelper.logout(this, tokenManager)
        );
        findViewById(R.id.btnDepartmentRefresh).setOnClickListener(v -> loadDashboard(tokenManager));
        findViewById(R.id.btnDepartmentManagement).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadManagementActivity.class)));
        findViewById(R.id.btnDepartmentStudents).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadStudentListActivity.class)));
        findViewById(R.id.btnDepartmentLecturers).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadLecturerListActivity.class)));
        findViewById(R.id.btnDepartmentPrograms).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadProgramListActivity.class)));
        findViewById(R.id.btnDepartmentCourses).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadCourseListActivity.class)));
        findViewById(R.id.btnDepartmentSchedules).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadScheduleListActivity.class)));
        findViewById(R.id.btnDepartmentAttendance).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadAttendanceListActivity.class)));
        findViewById(R.id.btnDepartmentReports).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadReportActivity.class)));
        findViewById(R.id.btnDepartmentActivity).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadActivityListActivity.class)));
        findViewById(R.id.btnDepartmentProfile).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadProfileActivity.class)));
        findViewById(R.id.btnDepartmentAssignments).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadAssignmentListActivity.class)));
        findViewById(R.id.btnDepartmentEnrollments).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadEnrollmentListActivity.class)));
        findViewById(R.id.btnDepartmentSettings).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, DepartmentHeadManagementActivity.class)));

        loadDashboard(tokenManager);
    }

    private void loadDashboard(TokenManager tokenManager) {
        progress.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);
        String token = "Bearer " + tokenManager.getAccessToken();
        ApiService api = RetrofitClient.getApiService(this);
        api.getDepartmentHeadDashboard(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                progress.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load department dashboard.");
                    return;
                }
                Map<String, Object> body = response.body();
                Map<String, Object> department = asMap(body.get("department"));
                Map<String, Object> stats = asMap(body.get("statistics"));
                tvDepartmentName.setText(text(department.get("name"), "Department"));
                tvStudents.setText(count(stats.get("total_students")));
                tvLecturers.setText(count(stats.get("total_lecturers")));
                tvCourses.setText(count(stats.get("total_courses")));
                tvPrograms.setText(count(stats.get("total_programs")));
                tvTodayClasses.setText(count(stats.get("today_classes")));
                Object rate = stats.get("today_attendance_rate");
                tvAttendanceRate.setText(rate == null ? "N/A" : rate + "%");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                progress.setVisibility(View.GONE);
                showError("Network error. Check the server connection.");
            }
        });
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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
