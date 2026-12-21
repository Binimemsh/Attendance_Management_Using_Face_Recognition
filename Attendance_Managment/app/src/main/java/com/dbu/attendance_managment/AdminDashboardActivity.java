package com.dbu.attendance_managment;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.dbu.attendance_managment.admin.DashboardFormatter;
import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.PasswordValidator;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AdminModels;
import com.dbu.attendance_managment.models.AuthModels;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminDashboardActivity extends AppCompatActivity {

    private static final int DASHBOARD_AUDIT_LIMIT = 5;

    private TokenManager tokenManager;
    private Call<AdminModels.DashboardStats> statsCall;
    private Call<User> profileCall;

    // Tab views & bottom navigation
    private View tabDashboard;
    private View tabManagement;
    private View tabActivity;
    private View tabProfile;
    private BottomNavigationView bottomNav;

    // Dashboard controls & states
    private SwipeRefreshLayout swipeRefresh;
    private LinearProgressIndicator progressDashboard;
    private View layoutErrorBanner;
    private TextView tvErrorBanner;

    // Header views
    private TextView tvGreeting;
    private TextView tvAdminName;
    private TextView tvHeaderBadge;
    private TextView tvAvatarInitials;

    // Stat cards
    private View cardStatStudents;
    private View cardStatLecturers;
    private View cardStatDepartments;
    private View cardStatCourses;
    private View cardStatPrograms;
    private View cardStatAccounts;

    // Activity & Insights
    private LinearLayout llRecentActivityContainer;
    private View llEmptyAuditState;
    private LinearLayout llTabActivityList;
    private View llTabActivityEmpty;

    private TextView tvInsightActivePercent;
    private LinearProgressIndicator progressInsightActiveRatio;
    private TextView tvInsightActiveInactive;
    private TextView tvInsightRecentUsers;
    private TextView tvInsightStudentsCount;
    private TextView tvInsightLecturersCount;
    private TextView tvInsightAdminsCount;
    private TextView tvInsightClassroomsCount;

    // Profile tab views
    private TextView tvProfileInitials;
    private TextView tvProfileFullName;
    private TextView tvProfileUniversityId;
    private TextView tvProfileEmail;
    private TextView tvProfileDepartment;
    private TextView tvProfilePermission;
    private TextView tvProfileServerUrl;

    // State guards
    private boolean isLoadingStats = false;
    private boolean hasLoadedOnce = false;
    private User cachedUser;
    private AdminModels.DashboardStats cachedStats;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        tokenManager = new TokenManager(this);
        if (!isAuthorizedAdminSession()) {
            AuthHelper.logout(this, tokenManager);
            return;
        }

        initViews();
        bindInitialHeaderAndProfile();
        setupStatCardSkeletons();
        setupManagementSections();
        setupBottomNavigation();
        setupActions();

        loadDashboardData(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tvGreeting != null) {
            tvGreeting.setText(DashboardFormatter.getCurrentGreeting() + ",");
        }
        // Refresh data when returning from management or audit screens without duplicating initial load
        if (hasLoadedOnce && !isLoadingStats) {
            loadDashboardData(false);
        }
    }

    @Override
    protected void onDestroy() {
        if (statsCall != null) statsCall.cancel();
        if (profileCall != null) profileCall.cancel();
        super.onDestroy();
    }

    private boolean isAuthorizedAdminSession() {
        String token = tokenManager.getAccessToken();
        String role = tokenManager.getUserRole();
        return token != null && role != null && "ADMIN".equalsIgnoreCase(role.trim());
    }

    private void initViews() {
        tabDashboard = findViewById(R.id.tabDashboard);
        tabManagement = findViewById(R.id.tabManagement);
        tabActivity = findViewById(R.id.tabActivity);
        tabProfile = findViewById(R.id.tabProfile);
        bottomNav = findViewById(R.id.bottomNavAdmin);

        swipeRefresh = findViewById(R.id.swipeRefreshAdmin);
        progressDashboard = findViewById(R.id.progressAdmin);
        layoutErrorBanner = findViewById(R.id.layoutErrorBanner);
        tvErrorBanner = findViewById(R.id.tvErrorBanner);

        tvGreeting = findViewById(R.id.tvGreeting);
        tvAdminName = findViewById(R.id.tvAdminName);
        tvHeaderBadge = findViewById(R.id.tvHeaderBadge);
        tvAvatarInitials = findViewById(R.id.tvAvatarInitials);

        cardStatStudents = findViewById(R.id.cardStatStudents);
        cardStatLecturers = findViewById(R.id.cardStatLecturers);
        cardStatDepartments = findViewById(R.id.cardStatDepartments);
        cardStatCourses = findViewById(R.id.cardStatCourses);
        cardStatPrograms = findViewById(R.id.cardStatPrograms);
        cardStatAccounts = findViewById(R.id.cardStatAccounts);

        llRecentActivityContainer = findViewById(R.id.llRecentActivityContainer);
        llEmptyAuditState = findViewById(R.id.llEmptyAuditState);
        llTabActivityList = findViewById(R.id.llTabActivityList);
        llTabActivityEmpty = findViewById(R.id.llTabActivityEmpty);

        tvInsightActivePercent = findViewById(R.id.tvInsightActivePercent);
        progressInsightActiveRatio = findViewById(R.id.progressInsightActiveRatio);
        tvInsightActiveInactive = findViewById(R.id.tvInsightActiveInactive);
        tvInsightRecentUsers = findViewById(R.id.tvInsightRecentUsers);
        tvInsightStudentsCount = findViewById(R.id.tvInsightStudentsCount);
        tvInsightLecturersCount = findViewById(R.id.tvInsightLecturersCount);
        tvInsightAdminsCount = findViewById(R.id.tvInsightAdminsCount);
        tvInsightClassroomsCount = findViewById(R.id.tvInsightClassroomsCount);

        tvProfileInitials = findViewById(R.id.tvProfileInitials);
        tvProfileFullName = findViewById(R.id.tvProfileFullName);
        tvProfileUniversityId = findViewById(R.id.tvProfileUniversityId);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfileDepartment = findViewById(R.id.tvProfileDepartment);
        tvProfilePermission = findViewById(R.id.tvProfilePermission);
        tvProfileServerUrl = findViewById(R.id.tvProfileServerUrl);
    }

    private void bindInitialHeaderAndProfile() {
        String name = tokenManager.getUserName();
        String uniId = tokenManager.getUniversityId();
        String email = tokenManager.getUserEmail();
        String displayName = (name != null && !name.trim().isEmpty())
                ? name.trim()
                : (uniId != null ? uniId : "Administrator");
        String initials = DashboardFormatter.extractInitials(displayName, uniId);

        tvGreeting.setText(DashboardFormatter.getCurrentGreeting() + ",");
        tvAdminName.setText(displayName);
        tvAvatarInitials.setText(initials);

        tvProfileInitials.setText(initials);
        tvProfileFullName.setText(displayName);
        tvProfileUniversityId.setText(uniId != null ? uniId : "—");
        tvProfileEmail.setText("Email: " + (email != null && !email.isEmpty() ? email : "Not set"));
        tvProfileDepartment.setText("Department: Loading...");
        tvProfilePermission.setText("Permission Level: Administrator");
        tvProfileServerUrl.setText("Server: " + RetrofitClient.getBaseUrl(this));
    }

    private void setupStatCardSkeletons() {
        configureStatCard(cardStatStudents, R.drawable.ic_groups, R.color.brand_blue, R.color.brand_blue_tint,
                "Total Students", "—", null);
        configureStatCard(cardStatLecturers, R.drawable.ic_lecturer, R.color.tint_indigo_fg, R.color.tint_indigo_bg,
                "Total Lecturers", "—", null);
        configureStatCard(cardStatDepartments, R.drawable.ic_department, R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Departments", "—", null);
        configureStatCard(cardStatCourses, R.drawable.ic_course, R.color.tint_sky_fg, R.color.tint_sky_bg,
                "Courses", "—", null);
        configureStatCard(cardStatPrograms, R.drawable.ic_program, R.color.tint_amber_fg, R.color.tint_amber_bg,
                "Programs", "—", null);
        configureStatCard(cardStatAccounts, R.drawable.ic_manage_accounts, R.color.brand_navy, R.color.tint_slate_bg,
                "Total Accounts", "—", null);
    }

    private void setupManagementSections() {
        // Bind both Dashboard Management section and dedicated Management tab cleanly
        bindManagementGroup(
                R.id.dashMgmtUsers, R.id.dashMgmtDepartments, R.id.dashMgmtPrograms,
                R.id.dashMgmtCourses, R.id.dashMgmtSemesters, R.id.dashMgmtClassrooms,
                R.id.dashMgmtSchedules, R.id.dashMgmtEnrollments, R.id.dashMgmtAssignments
        );
        bindManagementGroup(
                R.id.tabMgmtUsers, R.id.tabMgmtDepartments, R.id.tabMgmtPrograms,
                R.id.tabMgmtCourses, R.id.tabMgmtSemesters, R.id.tabMgmtClassrooms,
                R.id.tabMgmtSchedules, R.id.tabMgmtEnrollments, R.id.tabMgmtAssignments
        );

        configureManagementCard(findViewById(R.id.dashMgmtFaceEnrollments), R.drawable.ic_person,
                R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Face Enrollment Verification",
                "Review and approve or reject submitted student face enrollments",
                () -> startActivity(new Intent(this, FaceEnrollmentReviewActivity.class)));
        configureManagementCard(findViewById(R.id.tabMgmtFaceEnrollments), R.drawable.ic_person,
                R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Face Enrollment Verification",
                "Review and approve or reject submitted student face enrollments",
                () -> startActivity(new Intent(this, FaceEnrollmentReviewActivity.class)));
    }

    private void bindManagementGroup(
            int usersId, int deptId, int progId, int courseId, int semId,
            int roomId, int schedId, int enrollId, int assignId) {

        configureManagementCard(findViewById(usersId), R.drawable.ic_manage_accounts,
                R.color.brand_blue, R.color.brand_blue_tint,
                "User Management", "Provision, activate, deactivate & reset passwords",
                () -> startActivity(new Intent(this, UserManagementActivity.class)));

        configureManagementCard(findViewById(deptId), R.drawable.ic_department,
                R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Department Management", "Create and organize university departments",
                () -> startActivity(new Intent(this, DepartmentManagementActivity.class)));

        configureManagementCard(findViewById(progId), R.drawable.ic_program,
                R.color.tint_amber_fg, R.color.tint_amber_bg,
                "Program Management", "Degree tracks, durations & department links",
                () -> openAcademicModule("Program"));

        configureManagementCard(findViewById(courseId), R.drawable.ic_course,
                R.color.tint_sky_fg, R.color.tint_sky_bg,
                "Course Management", "Catalog codes, credit hours & curriculum",
                () -> openAcademicModule("Course"));

        configureManagementCard(findViewById(semId), R.drawable.ic_calendar,
                R.color.tint_indigo_fg, R.color.tint_indigo_bg,
                "Semester Management", "Academic years, start/end dates & active term",
                () -> openAcademicModule("Semester"));

        configureManagementCard(findViewById(roomId), R.drawable.ic_classroom,
                R.color.tint_slate_fg, R.color.tint_slate_bg,
                "Classroom Management", "Lecture halls, labs, buildings & capacity",
                () -> openAcademicModule("Classroom"));

        configureManagementCard(findViewById(schedId), R.drawable.ic_schedule,
                R.color.brand_blue, R.color.brand_blue_tint,
                "Class Schedule Management", "Timetables with room & lecturer conflict checks",
                () -> openAcademicModule("Schedule"));

        configureManagementCard(findViewById(enrollId), R.drawable.ic_enrollment,
                R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Enrollment Management", "Register students into courses per semester",
                () -> openAcademicModule("Enrollment"));

        configureManagementCard(findViewById(assignId), R.drawable.ic_assignment,
                R.color.tint_indigo_fg, R.color.tint_indigo_bg,
                "Lecturer Assignment Management", "Assign faculty to courses & terms",
                () -> openAcademicModule("Lecturer Assignment"));
    }

    private void setupBottomNavigation() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_dashboard) {
                switchTab(tabDashboard);
                return true;
            } else if (id == R.id.nav_management) {
                switchTab(tabManagement);
                return true;
            } else if (id == R.id.nav_activity) {
                switchTab(tabActivity);
                return true;
            } else if (id == R.id.nav_profile) {
                switchTab(tabProfile);
                return true;
            }
            return false;
        });
    }

    private void switchTab(View activeTab) {
        tabDashboard.setVisibility(activeTab == tabDashboard ? View.VISIBLE : View.GONE);
        tabManagement.setVisibility(activeTab == tabManagement ? View.VISIBLE : View.GONE);
        tabActivity.setVisibility(activeTab == tabActivity ? View.VISIBLE : View.GONE);
        tabProfile.setVisibility(activeTab == tabProfile ? View.VISIBLE : View.GONE);
    }

    private void setupActions() {
        swipeRefresh.setColorSchemeColors(
                ContextCompat.getColor(this, R.color.brand_blue),
                ContextCompat.getColor(this, R.color.brand_navy));
        swipeRefresh.setOnRefreshListener(() -> loadDashboardData(false));

        findViewById(R.id.btnRefreshHeader).setOnClickListener(v -> loadDashboardData(true));
        findViewById(R.id.btnRetryDashboard).setOnClickListener(v -> loadDashboardData(true));
        findViewById(R.id.btnNotifications).setOnClickListener(v -> showNotificationsSummaryDialog());
        tvAvatarInitials.setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_profile));

        findViewById(R.id.btnOpenManagementTab).setOnClickListener(v ->
                bottomNav.setSelectedItemId(R.id.nav_management));
        findViewById(R.id.btnViewAllActivity).setOnClickListener(v ->
                startActivity(new Intent(this, AuditActivity.class)));
        findViewById(R.id.btnOpenFullAudit).setOnClickListener(v ->
                startActivity(new Intent(this, AuditActivity.class)));

        findViewById(R.id.btnProfileChangePassword).setOnClickListener(v -> showChangePasswordDialog());
        findViewById(R.id.btnProfileServerConfig).setOnClickListener(v -> showServerConfigDialog());
        findViewById(R.id.btnLogoutAdmin).setOnClickListener(v -> confirmLogout());
    }

    private void openAcademicModule(String entityName) {
        if ("Semester".equalsIgnoreCase(entityName)) {
            startActivity(new Intent(this, AdminSemesterManagementActivity.class));
            return;
        }
        if ("Course".equalsIgnoreCase(entityName)
                || "Classroom".equalsIgnoreCase(entityName)
                || "Schedule".equalsIgnoreCase(entityName)
                || "Lecturer Assignment".equalsIgnoreCase(entityName)) {
            Intent intent = new Intent(this, AdminAcademicModuleActivity.class);
            intent.putExtra(AcademicManagementActivity.EXTRA_ENTITY, entityName);
            startActivity(intent);
            return;
        }
        Intent intent = new Intent(this, AcademicManagementActivity.class);
        intent.putExtra(AcademicManagementActivity.EXTRA_ENTITY, entityName);
        startActivity(intent);
    }

    private void loadDashboardData(boolean showTopProgress) {
        if (isLoadingStats) return;

        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }

        isLoadingStats = true;
        layoutErrorBanner.setVisibility(View.GONE);
        if (showTopProgress && !swipeRefresh.isRefreshing()) {
            progressDashboard.setVisibility(View.VISIBLE);
        }

        ApiService api = RetrofitClient.getApiService(this);
        String authHeader = "Bearer " + access;

        if (cachedUser == null) {
            fetchUserProfile(api, authHeader);
        }

        statsCall = api.getAdminDashboardStats(authHeader);
        statsCall.enqueue(new Callback<AdminModels.DashboardStats>() {
            @Override
            public void onResponse(Call<AdminModels.DashboardStats> call,
                                   Response<AdminModels.DashboardStats> response) {
                if (isFinishing() || isDestroyed()) return;
                isLoadingStats = false;
                hasLoadedOnce = true;
                progressDashboard.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);

                if (response.code() == 401 || response.code() == 403) {
                    Toast.makeText(AdminDashboardActivity.this,
                            "Session unauthorized. Please sign in again.", Toast.LENGTH_LONG).show();
                    AuthHelper.logout(AdminDashboardActivity.this, tokenManager);
                    return;
                }

                if (!response.isSuccessful() || response.body() == null) {
                    showErrorState("Unable to load dashboard statistics (" + response.code() + ").");
                    return;
                }

                cachedStats = response.body();
                layoutErrorBanner.setVisibility(View.GONE);
                bindDashboardStats(cachedStats);
            }

            @Override
            public void onFailure(Call<AdminModels.DashboardStats> call, Throwable t) {
                if (isFinishing() || isDestroyed() || call.isCanceled()) return;
                isLoadingStats = false;
                progressDashboard.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                showErrorState("Network error: " + (t.getMessage() != null ? t.getMessage() : "Connection failed"));
            }
        });
    }

    private void fetchUserProfile(ApiService api, String authHeader) {
        profileCall = api.getUserProfile(authHeader);
        profileCall.enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful() && response.body() != null) {
                    cachedUser = response.body();
                    bindAuthenticatedUser(cachedUser);
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable t) {
                // Header remains safely populated from TokenManager cache
            }
        });
    }

    private void bindAuthenticatedUser(User user) {
        String displayName = user.getFullName();
        String initials = DashboardFormatter.extractInitials(displayName, user.getUniversityId());

        tvAdminName.setText(displayName);
        tvAvatarInitials.setText(initials);
        tvProfileInitials.setText(initials);
        tvProfileFullName.setText(displayName);
        tvProfileUniversityId.setText(user.getUniversityId());

        String email = user.getEmail();
        tvProfileEmail.setText("Email: " + (email != null && !email.isEmpty() ? email : "Not set"));

        String department = "Academic Administration";
        String perm = "Administrator";
        if (user.getAdminProfile() != null) {
            if (user.getAdminProfile().getDepartment() != null && !user.getAdminProfile().getDepartment().isEmpty()) {
                department = user.getAdminProfile().getDepartment();
            }
            if (user.getAdminProfile().getPermissionLevel() != null) {
                perm = DashboardFormatter.formatPermissionLevel(user.getAdminProfile().getPermissionLevel());
                tvHeaderBadge.setText(perm.toUpperCase(Locale.US));
                tvHeaderBadge.setVisibility(View.VISIBLE);
            }
        }
        tvProfileDepartment.setText("Department: " + department);
        tvProfilePermission.setText("Permission Level: " + perm);
    }

    private void bindDashboardStats(AdminModels.DashboardStats s) {
        int totalAccounts = s.activeAccounts + s.inactiveAccounts;
        String recentHint = s.recentAccounts7d > 0 ? "+" + s.recentAccounts7d + " (7d)" : s.activeAccounts + " active";

        configureStatCard(cardStatStudents, R.drawable.ic_groups, R.color.brand_blue, R.color.brand_blue_tint,
                "Total Students", String.valueOf(s.totalStudents), "Enrolled");
        configureStatCard(cardStatLecturers, R.drawable.ic_lecturer, R.color.tint_indigo_fg, R.color.tint_indigo_bg,
                "Total Lecturers", String.valueOf(s.totalLecturers), "Faculty");
        configureStatCard(cardStatDepartments, R.drawable.ic_department, R.color.tint_emerald_fg, R.color.tint_emerald_bg,
                "Departments", String.valueOf(s.totalDepartments), "Units");
        configureStatCard(cardStatCourses, R.drawable.ic_course, R.color.tint_sky_fg, R.color.tint_sky_bg,
                "Courses", String.valueOf(s.totalCourses), "Catalog");
        configureStatCard(cardStatPrograms, R.drawable.ic_program, R.color.tint_amber_fg, R.color.tint_amber_bg,
                "Programs", String.valueOf(s.totalPrograms), "Degrees");
        configureStatCard(cardStatAccounts, R.drawable.ic_manage_accounts, R.color.brand_navy, R.color.tint_slate_bg,
                "Total Accounts", String.valueOf(totalAccounts), recentHint);

        // Bind Recent Activity (Dashboard preview + Activity tab full list)
        List<AdminModels.AuditLog> logs = s.recentAuditLogs != null ? s.recentAuditLogs : Collections.emptyList();
        bindAuditFeed(llRecentActivityContainer, llEmptyAuditState, logs, DASHBOARD_AUDIT_LIMIT);
        bindAuditFeed(llTabActivityList, llTabActivityEmpty, logs, logs.size());

        // Bind Insights (strictly real backend counts)
        int activePct = DashboardFormatter.calculatePercentage(s.activeAccounts, totalAccounts);
        tvInsightActivePercent.setText(activePct + "% active");
        progressInsightActiveRatio.setProgress(activePct);
        tvInsightActiveInactive.setText(s.activeAccounts + " active • " + s.inactiveAccounts + " inactive");
        tvInsightRecentUsers.setText("+" + s.recentAccounts7d + " new (7d)");

        tvInsightStudentsCount.setText(String.valueOf(s.totalStudents));
        tvInsightLecturersCount.setText(String.valueOf(s.totalLecturers));
        tvInsightAdminsCount.setText(String.valueOf(s.totalAdmins));
        tvInsightClassroomsCount.setText(String.valueOf(s.totalClassrooms));
    }

    private void configureStatCard(View card, int iconRes, int fgColorRes, int bgColorRes,
                                   String label, String value, String hint) {
        if (card == null) return;
        FrameLayout iconBg = card.findViewById(R.id.flStatIconBg);
        ImageView icon = card.findViewById(R.id.ivStatIcon);
        TextView tvHint = card.findViewById(R.id.tvStatHint);
        TextView tvValue = card.findViewById(R.id.tvStatValue);
        TextView tvLabel = card.findViewById(R.id.tvStatLabel);

        int fg = ContextCompat.getColor(this, fgColorRes);
        int bg = ContextCompat.getColor(this, bgColorRes);

        iconBg.setBackgroundTintList(ColorStateList.valueOf(bg));
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(fg));
        tvValue.setText(value);
        tvLabel.setText(label);

        if (hint != null && !hint.isEmpty()) {
            tvHint.setVisibility(View.VISIBLE);
            tvHint.setText(hint);
        } else {
            tvHint.setVisibility(View.GONE);
        }
    }

    private void configureManagementCard(View card, int iconRes, int fgColorRes, int bgColorRes,
                                         String title, String subtitle, Runnable action) {
        if (card == null) return;
        FrameLayout iconBg = card.findViewById(R.id.flMgmtIconBg);
        ImageView icon = card.findViewById(R.id.ivMgmtIcon);
        TextView tvTitle = card.findViewById(R.id.tvMgmtTitle);
        TextView tvSubtitle = card.findViewById(R.id.tvMgmtSubtitle);

        iconBg.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes)));
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fgColorRes)));
        tvTitle.setText(title);
        tvSubtitle.setText(subtitle);
        tvTitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tvSubtitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.setContentDescription(title + ". " + subtitle);
        card.setOnClickListener(v -> action.run());
    }

    private void bindAuditFeed(LinearLayout container, View emptyView,
                               List<AdminModels.AuditLog> logs, int limit) {
        container.removeAllViews();
        if (logs == null || logs.isEmpty()) {
            container.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        container.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(this);
        int count = Math.min(logs.size(), limit);
        for (int i = 0; i < count; i++) {
            AdminModels.AuditLog log = logs.get(i);
            View row = inflater.inflate(R.layout.item_admin_audit_row, container, false);
            bindAuditRow(row, log);
            container.addView(row);

            if (i < count - 1) {
                View divider = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1);
                lp.setMarginStart(16);
                lp.setMarginEnd(16);
                divider.setLayoutParams(lp);
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.border_subtle));
                container.addView(divider);
            }
        }
    }

    private void bindAuditRow(View row, AdminModels.AuditLog log) {
        FrameLayout iconBg = row.findViewById(R.id.flAuditIconBg);
        ImageView icon = row.findViewById(R.id.ivAuditIcon);
        TextView tvTitle = row.findViewById(R.id.tvAuditTitle);
        TextView tvMeta = row.findViewById(R.id.tvAuditMeta);

        String actionLabel = DashboardFormatter.formatAuditAction(log.action);
        String target = (log.target_repr != null && !log.target_repr.isEmpty())
                ? " — " + log.target_repr : "";
        tvTitle.setText(actionLabel + target);

        String actor = (log.actor_name != null && !log.actor_name.isEmpty())
                ? log.actor_name
                : (log.actor_id != null && !log.actor_id.isEmpty() ? log.actor_id : "System");
        String time = DashboardFormatter.formatAuditTimestamp(log.timestamp);
        tvMeta.setText(actor + " • " + time);

        String raw = log.action != null ? log.action.toUpperCase(Locale.US) : "";
        int iconRes = R.drawable.ic_history;
        int fgRes = R.color.brand_blue;
        int bgRes = R.color.brand_blue_tint;

        if (raw.contains("DEACTIVATED") || raw.contains("DELETED")) {
            iconRes = R.drawable.ic_manage_accounts;
            fgRes = R.color.status_error;
            bgRes = R.color.status_error_bg;
        } else if (raw.contains("PASSWORD")) {
            iconRes = R.drawable.ic_manage_accounts;
            fgRes = R.color.tint_amber_fg;
            bgRes = R.color.tint_amber_bg;
        } else if (raw.contains("DEPARTMENT") || raw.contains("COURSE") || raw.contains("PROGRAM")) {
            iconRes = R.drawable.ic_department;
            fgRes = R.color.tint_emerald_fg;
            bgRes = R.color.tint_emerald_bg;
        } else if (raw.contains("ENROLL") || raw.contains("ASSIGN")) {
            iconRes = R.drawable.ic_enrollment;
            fgRes = R.color.tint_indigo_fg;
            bgRes = R.color.tint_indigo_bg;
        }

        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fgRes)));
        iconBg.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, bgRes)));
    }

    private void showErrorState(String message) {
        tvErrorBanner.setText(message);
        layoutErrorBanner.setVisibility(View.VISIBLE);
    }

    private void showNotificationsSummaryDialog() {
        StringBuilder msg = new StringBuilder();
        if (cachedStats == null || cachedStats.recentAuditLogs == null || cachedStats.recentAuditLogs.isEmpty()) {
            msg.append("No recent administrative events recorded.");
        } else {
            int max = Math.min(3, cachedStats.recentAuditLogs.size());
            for (int i = 0; i < max; i++) {
                AdminModels.AuditLog log = cachedStats.recentAuditLogs.get(i);
                msg.append("• ")
                        .append(DashboardFormatter.formatAuditAction(log.action))
                        .append(" (")
                        .append(DashboardFormatter.formatAuditTimestamp(log.timestamp))
                        .append(")\n");
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Recent Administrative Alerts")
                .setMessage(msg.toString().trim())
                .setNegativeButton("Close", null)
                .setPositiveButton("Open Activity", (d, w) ->
                        startActivity(new Intent(this, AuditActivity.class)))
                .show();
    }

    private void showChangePasswordDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        TextInputEditText etOld = dialogView.findViewById(R.id.etOldPassword);
        TextInputEditText etNew = dialogView.findViewById(R.id.etNewPassword);
        TextInputEditText etConfirm = dialogView.findViewById(R.id.etConfirmNewPassword);
        TextView tvError = dialogView.findViewById(R.id.tvChangePassError);
        MaterialButton btnSubmit = dialogView.findViewById(R.id.btnSubmitChangePassword);
        ProgressBar pbLoading = dialogView.findViewById(R.id.pbChangePassLoading);

        TextView tvNotice = dialogView.findViewById(R.id.tvChangePassNotice);
        tvNotice.setText("Update your administrator password (minimum 12 characters with uppercase, lowercase, number, and symbol).");

        btnSubmit.setOnClickListener(v -> {
            String oldPass = etOld.getText() != null ? etOld.getText().toString().trim() : "";
            String newPass = etNew.getText() != null ? etNew.getText().toString().trim() : "";
            String confirmPass = etConfirm.getText() != null ? etConfirm.getText().toString().trim() : "";

            if (oldPass.isEmpty()) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("Please enter your current password.");
                return;
            }
            String err = PasswordValidator.getValidationMessage(newPass);
            if (err != null) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText(err);
                return;
            }
            if (!newPass.equals(confirmPass)) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("New passwords do not match.");
                return;
            }

            String token = tokenManager.getAccessToken();
            if (token == null) {
                AuthHelper.logout(this, tokenManager);
                return;
            }

            tvError.setVisibility(View.GONE);
            pbLoading.setVisibility(View.VISIBLE);
            btnSubmit.setEnabled(false);

            RetrofitClient.getApiService(this)
                    .changePassword("Bearer " + token,
                            new AuthModels.ChangePasswordRequest(oldPass, newPass, confirmPass))
                    .enqueue(new Callback<AuthModels.ApiResponse>() {
                        @Override
                        public void onResponse(Call<AuthModels.ApiResponse> call,
                                               Response<AuthModels.ApiResponse> response) {
                            if (isFinishing() || isDestroyed()) return;
                            pbLoading.setVisibility(View.GONE);
                            btnSubmit.setEnabled(true);
                            if (response.isSuccessful()) {
                                Toast.makeText(AdminDashboardActivity.this,
                                        "Password updated successfully.", Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            } else {
                                tvError.setVisibility(View.VISIBLE);
                                tvError.setText("Password change failed. Verify current password.");
                            }
                        }

                        @Override
                        public void onFailure(Call<AuthModels.ApiResponse> call, Throwable t) {
                            if (isFinishing() || isDestroyed()) return;
                            pbLoading.setVisibility(View.GONE);
                            btnSubmit.setEnabled(true);
                            tvError.setVisibility(View.VISIBLE);
                            tvError.setText("Network error: " + t.getMessage());
                        }
                    });
        });

        dialog.show();
    }

    private void showServerConfigDialog() {
        String currentUrl = RetrofitClient.getBaseUrl(this);
        EditText input = new EditText(this);
        input.setHint("e.g. 10.0.2.2:8000 or 192.168.1.10:8000");
        input.setText(currentUrl.replace("http://", "").replace("/", ""));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 16);
        layout.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Configure Server Host")
                .setMessage("Enter backend IP and port:")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String host = input.getText().toString().trim();
                    if (!host.isEmpty()) {
                        RetrofitClient.setBaseUrl(this, host);
                        String updated = RetrofitClient.getBaseUrl(this);
                        tvProfileServerUrl.setText("Server: " + updated);
                        Toast.makeText(this, "Server updated to " + updated, Toast.LENGTH_SHORT).show();
                        loadDashboardData(true);
                    }
                })
                .show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Sign out of the Administrator account?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Sign Out", (d, w) -> AuthHelper.logout(this, tokenManager))
                .show();
    }
}
