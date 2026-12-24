package com.dbu.attendance_managment;

import android.os.Bundle;
import android.content.Intent;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.models.AcademicModels;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import android.view.View;
import java.util.Map;

public class StudentDashboardActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_dashboard);

        TokenManager tokenManager = new TokenManager(this);

        findViewById(R.id.btnStudentNotificationsTop).setOnClickListener(v ->
                openModule("notifications"));
        findViewById(R.id.tvStudentAvatar).setOnClickListener(v ->
                openModule("profile"));
        setupBottomNavigation();

        configureQuickAction(R.id.btnStudentProfile, R.drawable.ic_person, "Profile");
        configureQuickAction(R.id.btnStudentCourses, R.drawable.ic_course, "My Courses");
        configureQuickAction(R.id.btnStudentAttendance, R.drawable.ic_history, "Attendance");
        configureQuickAction(R.id.btnStudentSchedule, R.drawable.ic_schedule, "Timetable");
        configureQuickAction(R.id.btnStudentCalendar, R.drawable.ic_calendar, "Calendar");
        configureQuickAction(R.id.btnStudentPlanner, R.drawable.ic_assignment, "Planner");
        configureQuickAction(R.id.btnStudentNotifications, R.drawable.ic_notifications, "Notifications");
        configureQuickAction(R.id.btnStudentFace, R.drawable.ic_fingerprint, "My Face");

        bindModuleButton(R.id.btnStudentProfile, "profile");
        bindModuleButton(R.id.btnStudentCourses, "courses");
        bindModuleButton(R.id.btnStudentAttendance, "attendance");
        bindModuleButton(R.id.btnStudentSchedule, "schedule");
        bindModuleButton(R.id.btnStudentCalendar, "calendar");
        bindModuleButton(R.id.btnStudentPlanner, "planner");
        bindModuleButton(R.id.btnStudentNotifications, "notifications");
        findViewById(R.id.btnStudentFace).setOnClickListener(v ->
                startActivity(new Intent(this, FaceEnrollmentActivity.class)));
        findViewById(R.id.btnStudentDashboardRetry).setOnClickListener(v ->
                loadDashboard(new TokenManager(this)));

        loadDashboard(tokenManager);
    }

    private void openModule(String module) {
        Intent intent = new Intent(this, StudentModuleActivity.class);
        intent.putExtra(StudentModuleActivity.EXTRA_MODULE, module);
        startActivity(intent);
    }

    private void setupBottomNavigation() {
        BottomNavigationView navigation = findViewById(R.id.studentBottomNav);
        navigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.student_nav_courses) openModule("courses");
            else if (id == R.id.student_nav_attendance) openModule("attendance");
            else if (id == R.id.student_nav_schedule) openModule("schedule");
            else if (id == R.id.student_nav_profile) openModule("profile");
            else return true;
            return true;
        });
    }

    private void loadDashboard(TokenManager tokenManager) {
        if (!tokenManager.isLoggedIn()) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        findViewById(R.id.progressStudentDashboard).setVisibility(View.VISIBLE);
        findViewById(R.id.layoutStudentDashboardError).setVisibility(View.GONE);
        findViewById(R.id.scrollStudentDashboard).setVisibility(View.INVISIBLE);
        String authorization = "Bearer " + tokenManager.getAccessToken();
        RetrofitClient.getApiService(this)
                .getStudentDashboard(authorization)
                .enqueue(new Callback<AcademicModels.StudentDashboard>() {
                    @Override
                    public void onResponse(Call<AcademicModels.StudentDashboard> call,
                                           Response<AcademicModels.StudentDashboard> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            findViewById(R.id.progressStudentDashboard).setVisibility(View.GONE);
                            findViewById(R.id.layoutStudentDashboardError).setVisibility(View.VISIBLE);
                            ((TextView) findViewById(R.id.tvStudentDashboardError)).setText(
                                    "Unable to load student dashboard (" + response.code() + ").");
                            return;
                        }
                        findViewById(R.id.progressStudentDashboard).setVisibility(View.GONE);
                        findViewById(R.id.layoutStudentDashboardError).setVisibility(View.GONE);
                        findViewById(R.id.scrollStudentDashboard).setVisibility(View.VISIBLE);
                        bindDashboard(response.body());
                        loadFaceStatus(tokenManager);
                    }

                    @Override
                    public void onFailure(Call<AcademicModels.StudentDashboard> call, Throwable t) {
                        findViewById(R.id.progressStudentDashboard).setVisibility(View.GONE);
                        findViewById(R.id.layoutStudentDashboardError).setVisibility(View.VISIBLE);
                        ((TextView) findViewById(R.id.tvStudentDashboardError)).setText(
                                "Network error. Check your connection and retry.");
                    }
                });
    }

    private void bindDashboard(AcademicModels.StudentDashboard dashboard) {
        if (dashboard.student != null) {
            int hour = java.time.LocalTime.now().getHour();
            String greeting = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
            ((TextView) findViewById(R.id.tvStudentWelcome)).setText(
                    greeting + ", " + dashboard.student.fullName);
            ((TextView) findViewById(R.id.tvStudentIdentity)).setText(
                    dashboard.student.universityId + "  |  " +
                            (dashboard.student.department != null ? dashboard.student.department : "Department unavailable"));
            ((TextView) findViewById(R.id.tvStudentAcademic)).setText(
                    (dashboard.student.program != null ? dashboard.student.program : "Program unavailable") +
                            "  |  " + (dashboard.student.semester != null ? dashboard.student.semester : "Semester unavailable"));
            String[] nameParts = dashboard.student.fullName.trim().split("\\s+");
            String initials = "";
            if (nameParts.length > 0) initials += Character.toUpperCase(nameParts[0].charAt(0));
            if (nameParts.length > 1) initials += Character.toUpperCase(nameParts[nameParts.length - 1].charAt(0));
            ((TextView) findViewById(R.id.tvStudentAvatar)).setText(initials);
        }

        if (dashboard.statistics != null) {
            setValue(R.id.tvEnrolledCourses, "Courses",
                    dashboard.statistics.enrolledCourses);
            setValue(R.id.tvOverallAttendance, "Attendance",
                    dashboard.statistics.overallAttendance == null
                            ? null : String.format(java.util.Locale.US, "%.1f%%",
                            dashboard.statistics.overallAttendance));
            setValue(R.id.tvClassesAttended, "Attended",
                    dashboard.statistics.classesAttended);
            setValue(R.id.tvClassesMissed, "Missed",
                    dashboard.statistics.classesMissed);
            TextView unreadBadge = findViewById(R.id.tvStudentUnreadBadge);
            Integer unread = dashboard.statistics.unreadNotifications;
            if (unread != null && unread > 0) {
                unreadBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
                unreadBadge.setVisibility(View.VISIBLE);
            } else {
                unreadBadge.setVisibility(View.GONE);
            }
        }

        TextView activitiesView = findViewById(R.id.tvUpcomingActivities);
        if (dashboard.upcoming_activities == null || dashboard.upcoming_activities.isEmpty()) {
            activitiesView.setText("No upcoming activities available.");
        } else {
            StringBuilder activities = new StringBuilder();
            for (Object activity : dashboard.upcoming_activities) {
                if (activities.length() > 0) activities.append("\n\n");
                if (activity instanceof Map) {
                    Map<?, ?> map = (Map<?, ?>) activity;
                    Object title = map.get("title");
                    Object date = map.get("date");
                    Object category = map.get("category");
                    activities.append(title != null ? title : "Activity");
                    if (category != null) activities.append(" | ").append(category);
                    if (date != null) activities.append("\n").append(date);
                } else {
                    activities.append(activity);
                }
            }
            activitiesView.setText(activities.toString());
        }

        TextView scheduleView = findViewById(R.id.tvTodaySchedule);
        if (dashboard.today_schedule == null || dashboard.today_schedule.isEmpty()) {
            scheduleView.setText("No classes scheduled for today.");
        } else {
            StringBuilder schedule = new StringBuilder();
            for (AcademicModels.StudentDashboard.TodaySchedule item : dashboard.today_schedule) {
                if (schedule.length() > 0) schedule.append("\n\n");
                schedule.append(item.courseCode).append(" - ").append(item.courseTitle)
                        .append("\n").append(item.startTime).append(" - ").append(item.endTime);
                if (item.classroom != null) schedule.append("  |  ").append(item.classroom);
                if (item.lecturerName != null) schedule.append("\n").append(item.lecturerName);
            }
            scheduleView.setText(schedule.toString());
        }
    }

    private void loadFaceStatus(TokenManager tokenManager) {
        RetrofitClient.getApiService(this)
                .getFaceEnrollmentStatus("Bearer " + tokenManager.getAccessToken())
                .enqueue(new retrofit2.Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            String status = String.valueOf(
                                    response.body().getOrDefault("status", "NOT_REGISTERED"));
                            configureQuickAction(R.id.btnStudentFace, R.drawable.ic_fingerprint,
                                    "My Face\n" + statusLabel(status));
                        } else {
                            configureQuickAction(R.id.btnStudentFace, R.drawable.ic_fingerprint,
                                    "My Face\nStatus unavailable");
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        configureQuickAction(R.id.btnStudentFace, R.drawable.ic_fingerprint,
                                "My Face\nStatus unavailable");
                    }
                });
    }

    private String statusLabel(String status) {
        switch (status) {
            case "PENDING_VERIFICATION":
            case "PENDING_PROCESSING":
                return "Pending";
            case "VERIFIED":
                return "Verified";
            case "REJECTED":
                return "Rejected";
            case "SUSPENDED":
                return "Suspended";
            default:
                return "Not registered";
        }
    }

    private void configureQuickAction(int cardId, int iconRes, String label) {
        View card = findViewById(cardId);
        if (card == null) return;
        android.widget.ImageView icon = card.findViewById(R.id.ivStudentQuickIcon);
        TextView text = card.findViewById(R.id.tvStudentQuickLabel);
        if (icon != null) icon.setImageResource(iconRes);
        if (text != null) text.setText(label);
    }

    private void setValue(int viewId, String label, Object value) {
        ((TextView) findViewById(viewId)).setText(
                label + "\n" + (value == null ? "Unavailable" : value));
    }

    private void bindModuleButton(int viewId, String module) {
        findViewById(viewId).setOnClickListener(v -> {
            Intent intent = new Intent(this, StudentModuleActivity.class);
            intent.putExtra(StudentModuleActivity.EXTRA_MODULE, module);
            startActivity(intent);
        });
    }
}
