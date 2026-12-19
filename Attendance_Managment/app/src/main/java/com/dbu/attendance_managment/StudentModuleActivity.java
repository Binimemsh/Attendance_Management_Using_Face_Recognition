package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

@SuppressWarnings({"rawtypes", "unchecked"})
public class StudentModuleActivity extends AppCompatActivity {
    public static final String EXTRA_MODULE = "module";

    private String module;
    private TokenManager tokenManager;
    private ApiService api;
    private LinearLayout content;
    private View loadingView;
    private View errorView;
    private View scrollView;
    private TextView errorText;
    private ExtendedFloatingActionButton fab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_module);

        module = getIntent().getStringExtra(EXTRA_MODULE);
        if (module == null) module = "profile";
        tokenManager = new TokenManager(this);
        api = RetrofitClient.getApiService(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbarStudentModule);
        toolbar.setTitle(moduleTitle(module));
        toolbar.setNavigationIcon(androidx.core.content.ContextCompat.getDrawable(
                this, R.drawable.ic_arrow_back));
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        content = findViewById(R.id.llStudentModuleContent);
        loadingView = findViewById(R.id.layoutStudentLoading);
        errorView = findViewById(R.id.layoutStudentError);
        scrollView = findViewById(R.id.scrollStudentModule);
        errorText = findViewById(R.id.tvStudentError);
        fab = findViewById(R.id.fabStudentModule);

        findViewById(R.id.btnStudentRetry).setOnClickListener(v -> loadModule());
        if ("planner".equals(module)) {
            fab.setText("Add task");
            fab.setVisibility(View.VISIBLE);
            fab.setOnClickListener(v -> showPlannerDialog(null));
        } else if ("notifications".equals(module)) {
            fab.setText("Mark all read");
            fab.setVisibility(View.VISIBLE);
            fab.setOnClickListener(v -> markAllNotificationsRead());
        }

        loadModule();
    }

    private String authorization() {
        return "Bearer " + tokenManager.getAccessToken();
    }

    private void loadModule() {
        showLoading();
        Call<?> call;
        switch (module) {
            case "courses":
                call = api.getStudentCourses(authorization());
                break;
            case "attendance":
                call = api.getStudentAttendance(authorization());
                break;
            case "schedule":
                call = api.getStudentSchedule(authorization());
                break;
            case "calendar":
                call = api.getStudentCalendar(authorization());
                break;
            case "planner":
                call = api.getStudentPlanner(authorization());
                break;
            case "notifications":
                call = api.getStudentNotifications(authorization());
                break;
            case "settings":
                showSettings();
                return;
            default:
                call = api.getStudentProfile(authorization());
                break;
        }

        ((Call) call).enqueue(new Callback<Object>() {
            @Override
            public void onResponse(Call<Object> call, Response<Object> response) {
                if (response.code() == 401 || response.code() == 403) {
                    showUnauthorized();
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load " + moduleTitle(module) +
                            " (" + response.code() + ").");
                    return;
                }
                bindResponse(response.body());
            }

            @Override
            public void onFailure(Call<Object> call, Throwable throwable) {
                showError("Network error. Check your connection and try again.");
            }
        });
    }

    private void showLoading() {
        loadingView.setVisibility(View.VISIBLE);
        errorView.setVisibility(View.GONE);
        scrollView.setVisibility(View.GONE);
    }

    private void showError(String message) {
        loadingView.setVisibility(View.GONE);
        errorView.setVisibility(View.VISIBLE);
        scrollView.setVisibility(View.GONE);
        errorText.setText(message);
    }

    private void showUnauthorized() {
        AuthHelper.logout(this, tokenManager);
    }

    private void showSuccess() {
        loadingView.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        scrollView.setVisibility(View.VISIBLE);
    }

    private void bindResponse(Object body) {
        content.removeAllViews();
        showSuccess();

        if (body instanceof List) {
            List<?> items = (List<?>) body;
            if (items.isEmpty()) {
                addEmptyState(moduleEmptyMessage(module));
                return;
            }
            if ("notifications".equals(module)) {
                addNotificationCards(items);
            } else if ("planner".equals(module)) {
                addPlannerCards(items);
            } else {
                for (Object item : items) {
                    if (item instanceof Map) addRecordCard((Map<?, ?>) item);
                }
            }
            return;
        }

        if (body instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) body;
            if ("profile".equals(module)) {
                addProfileCards(map);
            } else {
                addRecordCard(map);
            }
        }
    }

    private void addRecordCard(Map<?, ?> map) {
        View card = LayoutInflater.from(this).inflate(
                R.layout.item_student_record_card, content, false);
        TextView title = card.findViewById(R.id.tvStudentRecordTitle);
        TextView meta = card.findViewById(R.id.tvStudentRecordMeta);
        TextView status = card.findViewById(R.id.tvStudentRecordStatus);

        String titleText = first(map, "title", "course_title", "course_code",
                "name", "university_id", "student_name");
        if (titleText.isEmpty()) titleText = first(map, "status", "category", "Record");
        title.setText(titleText);

        StringBuilder metaText = new StringBuilder();
        appendMeta(metaText, map, "code", "course_code", "lecturer", "classroom",
                "start_time", "end_time", "date", "category", "department",
                "program", "semester", "description", "due_date", "priority");
        meta.setText(metaText.length() == 0
                ? "No additional details available."
                : metaText.toString());

        String statusText = first(map, "status", "is_read", "attendance_percentage");
        if (!statusText.isEmpty()) {
            status.setText(statusText);
            status.setVisibility(View.VISIBLE);
        }
        content.addView(card);
    }

    private void addProfileCards(Map<?, ?> map) {
        addSectionHeader("Personal information");
        addRecordCard(selectMap(map,
                "full_name", "university_id", "email", "phone_number"));
        addSectionHeader("Academic information");
        addRecordCard(selectMap(map,
                "department_name", "department", "program_name", "degree_level",
                "admission_year", "status", "semester"));

        TextView editNote = new TextView(this);
        editNote.setText("University-controlled academic fields are read-only.");
        editNote.setTextColor(androidx.core.content.ContextCompat.getColor(
                this, R.color.ink_secondary));
        editNote.setPadding(8, 12, 8, 20);
        content.addView(editNote);

        com.google.android.material.button.MaterialButton settings =
                new com.google.android.material.button.MaterialButton(this);
        settings.setText("Open account settings");
        settings.setOnClickListener(v -> {
            Intent intent = new Intent(this, StudentModuleActivity.class);
            intent.putExtra(EXTRA_MODULE, "settings");
            startActivity(intent);
        });
        content.addView(settings);
    }

    private void addPlannerCards(List<?> items) {
        for (Object object : items) {
            if (!(object instanceof Map)) continue;
            Map<?, ?> task = (Map<?, ?>) object;
            View card = LayoutInflater.from(this).inflate(
                    R.layout.item_student_record_card, content, false);
            TextView title = card.findViewById(R.id.tvStudentRecordTitle);
            TextView meta = card.findViewById(R.id.tvStudentRecordMeta);
            TextView status = card.findViewById(R.id.tvStudentRecordStatus);
            title.setText(first(task, "title", "Task"));
            meta.setText(
                    first(task, "category", "Category unavailable") +
                            " | " + first(task, "due_date", "No due date") +
                            (value(task, "due_time").isEmpty()
                                    ? "" : " at " + value(task, "due_time")) +
                            "\n" + first(task, "description", "No description"));
            status.setText(first(task, "status", "PENDING"));
            status.setVisibility(View.VISIBLE);

            int id = integerValue(task, "id");
            card.setOnClickListener(v -> showPlannerDialog(task));
            content.addView(card);
        }
    }

    private void addNotificationCards(List<?> items) {
        for (Object object : items) {
            if (!(object instanceof Map)) continue;
            Map<?, ?> notification = (Map<?, ?>) object;
            View card = LayoutInflater.from(this).inflate(
                    R.layout.item_student_record_card, content, false);
            TextView title = card.findViewById(R.id.tvStudentRecordTitle);
            TextView meta = card.findViewById(R.id.tvStudentRecordMeta);
            TextView status = card.findViewById(R.id.tvStudentRecordStatus);
            title.setText(first(notification, "title", "Notification"));
            meta.setText(
                    first(notification, "description", "No description") +
                            "\n" + first(notification, "created_at", ""));
            boolean isRead = "true".equalsIgnoreCase(
                    value(notification, "is_read"));
            status.setText(isRead ? "Read" : "Unread");
            status.setVisibility(View.VISIBLE);
            int id = integerValue(notification, "id");
            card.setOnClickListener(v -> markNotificationRead(id));
            content.addView(card);
        }
    }

    private void addSectionHeader(String title) {
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextAppearance(this, R.style.TextAppearance_DBU_SectionTitle);
        header.setPadding(4, 16, 4, 8);
        content.addView(header);
    }

    private void addEmptyState(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(androidx.core.content.ContextCompat.getColor(
                this, R.color.ink_secondary));
        empty.setGravity(android.view.Gravity.CENTER);
        empty.setPadding(24, 48, 24, 48);
        content.addView(empty);
    }

    private void showSettings() {
        content.removeAllViews();
        showSuccess();
        addSectionHeader("Account and security");

        addActionCard("Change password", "Update your existing account password.",
                v -> showChangePasswordDialog());
        addActionCard("Face enrollment", "View and manage your university face enrollment.",
                v -> startActivity(new Intent(this, FaceEnrollmentActivity.class)));
        addActionCard("Notifications", "Open the notification center.",
                v -> {
                    Intent intent = new Intent(this, StudentModuleActivity.class);
                    intent.putExtra(EXTRA_MODULE, "notifications");
                    startActivity(intent);
                });
        addActionCard("Privacy information", "Face recognition and attendance data are handled according to university policy.",
                null);
        addActionCard("Logout", "Securely end this device session.",
                v -> new MaterialAlertDialogBuilder(this)
                        .setTitle("Logout")
                        .setMessage("End your current student session?")
                        .setPositiveButton("Logout", (d, w) ->
                                AuthHelper.logout(this, tokenManager))
                        .setNegativeButton("Cancel", null)
                        .show());
    }

    private void addActionCard(String title, String subtitle,
                               View.OnClickListener listener) {
        View card = LayoutInflater.from(this).inflate(
                R.layout.item_student_record_card, content, false);
        ((TextView) card.findViewById(R.id.tvStudentRecordTitle)).setText(title);
        ((TextView) card.findViewById(R.id.tvStudentRecordMeta)).setText(subtitle);
        if (listener != null) card.setOnClickListener(listener);
        content.addView(card);
    }

    private void showChangePasswordDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(48, 16, 48, 8);

        TextInputEditText oldPassword = addPasswordField(form, "Current password");
        TextInputEditText newPassword = addPasswordField(form, "New password");
        TextInputEditText confirmPassword = addPasswordField(form, "Confirm new password");

        new MaterialAlertDialogBuilder(this)
                .setTitle("Change password")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Update", null)
                .create();
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).create();
        dialog.setTitle("Change password");
        dialog.setView(form);
        dialog.setButton(AlertDialog.BUTTON_NEGATIVE, "Cancel", (d, w) -> d.dismiss());
        dialog.setButton(AlertDialog.BUTTON_POSITIVE, "Update", (d, w) -> {
            Map<String, Object> body = new HashMap<>();
            body.put("old_password", text(oldPassword));
            body.put("new_password", text(newPassword));
            body.put("confirm_password", text(confirmPassword));
            api.changePassword(authorization(),
                            new com.dbu.attendance_managment.models.AuthModels.ChangePasswordRequest(
                                    text(oldPassword), text(newPassword), text(confirmPassword)))
                    .enqueue(new Callback<com.dbu.attendance_managment.models.AuthModels.ApiResponse>() {
                        @Override
                        public void onResponse(
                                Call<com.dbu.attendance_managment.models.AuthModels.ApiResponse> call,
                                Response<com.dbu.attendance_managment.models.AuthModels.ApiResponse> response) {
                            if (response.isSuccessful()) {
                                Toast.makeText(StudentModuleActivity.this,
                                        "Password updated.", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(StudentModuleActivity.this,
                                        "Password update failed.", Toast.LENGTH_LONG).show();
                            }
                        }
                        @Override
                        public void onFailure(
                                Call<com.dbu.attendance_managment.models.AuthModels.ApiResponse> call,
                                Throwable throwable) {
                            Toast.makeText(StudentModuleActivity.this,
                                    "Network error.", Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        dialog.show();
    }

    private TextInputEditText addPasswordField(LinearLayout form, String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(edit);
        form.addView(layout);
        return edit;
    }

    private void showPlannerDialog(Map<?, ?> existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(48, 16, 48, 8);
        TextInputEditText title = addTextField(form, "Task title");
        TextInputEditText description = addTextField(form, "Description");
        TextInputEditText dueDate = addTextField(form, "Due date (YYYY-MM-DD)");

        if (existing != null) {
            title.setText(value(existing, "title"));
            description.setText(value(existing, "description"));
            dueDate.setText(value(existing, "due_date"));
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Add study task" : "Edit study task")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(existing == null ? "Create" : "Save",
                        (dialog, which) -> {
                            Map<String, Object> body = new HashMap<>();
                            body.put("title", text(title));
                            body.put("description", text(description));
                            body.put("due_date", text(dueDate));
                            body.put("category", "STUDY");
                            body.put("priority", "MEDIUM");
                            body.put("status", existing == null
                                    ? "PENDING" : value(existing, "status"));
                            body.put("reminder_enabled", false);
                            if (existing == null) {
                                api.createStudentPlannerTask(authorization(), body)
                                        .enqueue(new EmptyCallback("Task created."));
                            } else {
                                api.updateStudentPlannerTask(
                                                authorization(),
                                                integerValue(existing, "id"), body)
                                        .enqueue(new EmptyCallback("Task updated."));
                            }
                        })
                .show();
    }

    private TextInputEditText addTextField(LinearLayout form, String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        layout.addView(edit);
        form.addView(layout);
        return edit;
    }

    private void markNotificationRead(int id) {
        api.markStudentNotificationRead(authorization(), id)
                .enqueue(new EmptyCallback("Notification marked as read."));
    }

    private void markAllNotificationsRead() {
        api.markAllStudentNotificationsRead(authorization())
                .enqueue(new EmptyCallback("All notifications marked as read."));
    }

    private class EmptyCallback implements Callback<Map<String, Object>> {
        private final String successMessage;
        EmptyCallback(String successMessage) {
            this.successMessage = successMessage;
        }
        @Override
        public void onResponse(Call<Map<String, Object>> call,
                               Response<Map<String, Object>> response) {
            if (response.isSuccessful()) {
                Toast.makeText(StudentModuleActivity.this,
                        successMessage, Toast.LENGTH_SHORT).show();
                loadModule();
            } else {
                Toast.makeText(StudentModuleActivity.this,
                        "Request failed (" + response.code() + ").",
                        Toast.LENGTH_SHORT).show();
            }
        }
        @Override
        public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
            Toast.makeText(StudentModuleActivity.this,
                    "Network error.", Toast.LENGTH_SHORT).show();
        }
    }

    private Map<?, ?> selectMap(Map<?, ?> map, String... keys) {
        Map<String, Object> selected = new HashMap<>();
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) {
                selected.put(key, map.get(key));
            }
        }
        return selected;
    }

    private void appendMeta(StringBuilder output, Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value == null || value.toString().trim().isEmpty()) continue;
            if (output.length() > 0) output.append("\n");
            output.append(key.replace('_', ' ')).append(": ").append(value);
        }
    }

    private String first(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null && !value.toString().trim().isEmpty()) {
                return value.toString();
            }
        }
        return "";
    }

    private String value(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private int integerValue(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private String text(TextView view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }

    private String moduleTitle(String moduleName) {
        switch (moduleName) {
            case "courses": return "My Courses";
            case "attendance": return "My Attendance";
            case "schedule": return "Timetable";
            case "calendar": return "Academic Calendar";
            case "planner": return "Study Planner";
            case "notifications": return "Notifications";
            case "settings": return "Settings";
            default: return "My Profile";
        }
    }

    private String moduleEmptyMessage(String moduleName) {
        switch (moduleName) {
            case "courses": return "No enrolled courses are available.";
            case "attendance": return "No attendance records are available.";
            case "schedule": return "No timetable entries are available.";
            case "calendar": return "No academic events or tasks are scheduled.";
            case "planner": return "No study tasks have been created.";
            case "notifications": return "No notifications are available.";
            default: return "No records are available.";
        }
    }
}
