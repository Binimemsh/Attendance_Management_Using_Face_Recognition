package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadAssignmentListActivity extends DepartmentHeadBaseListActivity {
    @Override
    protected String getListTitle() {
        return "Lecturer assignments";
    }

    @Override
    protected Call<Map<String, Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadAssignments(token, page, pageSize, search);
    }

    @Override
    protected Class<?> getCreateActivity() {
        return DepartmentHeadActivityListActivity.class;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        searchView.setHint("Search lecturer, course, semester or year");
        findViewById(R.id.btnDepartmentListCreate).setVisibility(View.VISIBLE);
        findViewById(R.id.btnDepartmentListCreate).setOnClickListener(v -> loadAssignmentOptions());
    }

    @Override
    protected void onRecordSelected(Map<String, Object> record) {
        int id = record.get("id") instanceof Number
                ? ((Number) record.get("id")).intValue() : 0;
        if (id <= 0) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove lecturer assignment?")
                .setMessage("Remove " + value(record.get("lecturer_name")) + " from "
                        + value(record.get("course_code")) + " for "
                        + value(record.get("semester_label")) + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> removeAssignment(id))
                .show();
    }

    private void loadAssignmentOptions() {
        progressBar.setVisibility(View.VISIBLE);
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load assignment choices.");
                    return;
                }
                List<Map<String, Object>> lecturers = activeOptions(
                        response.body().get("lecturers"), "account_active");
                List<Map<String, Object>> courses = activeOptions(
                        response.body().get("courses"), "status");
                List<Map<String, Object>> semesters = availableSemesters(
                        response.body().get("semesters"));
                if (lecturers.isEmpty() || courses.isEmpty() || semesters.isEmpty()) {
                    showError("Add an active department lecturer, course and available semester before assigning.");
                    return;
                }
                showAssignmentDialog(lecturers, courses, semesters);
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                progressBar.setVisibility(View.GONE);
                showError("Network error while loading assignment choices.");
            }
        });
    }

    private void showAssignmentDialog(List<Map<String, Object>> lecturers,
                                     List<Map<String, Object>> courses,
                                     List<Map<String, Object>> semesters) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(24, 8, 24, 4);

        DepartmentHeadDropdownField lecturerField = DepartmentHeadDropdownField.add(
                this, form, "Lecturer", "Search by name or DBU ID", lecturers,
                option -> value(option.get("name")) + " | " + value(option.get("university_id")));
        DepartmentHeadDropdownField courseField = DepartmentHeadDropdownField.add(
                this, form, "Course", "Search by course code or title", courses,
                option -> value(option.get("code")) + " - " + value(option.get("title")));
        DepartmentHeadDropdownField semesterField = DepartmentHeadDropdownField.add(
                this, form, "Academic semester", "Choose an active or upcoming semester", semesters,
                DepartmentHeadAssignmentListActivity::semesterLabel);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Assign lecturer to course")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Assign", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    boolean valid = true;
                    if (!lecturerField.hasSelection()) {
                        lecturerField.setError("Select a lecturer from the list.");
                        valid = false;
                    }
                    if (!courseField.hasSelection()) {
                        courseField.setError("Select a course from the list.");
                        valid = false;
                    }
                    if (!semesterField.hasSelection()) {
                        semesterField.setError("Select a semester from the list.");
                        valid = false;
                    }
                    if (!valid) return;

                    Map<String, Object> body = new HashMap<>();
                    body.put("lecturer", lecturerField.getSelectedId());
                    body.put("course", courseField.getSelectedId());
                    body.put("semester", semesterField.getSelectedId());
                    body.put("academic_year", semesterField.getSelectedOption().get("academic_year"));
                    if (lecturerField.getSelectedId() <= 0 || courseField.getSelectedId() <= 0
                            || semesterField.getSelectedId() <= 0) {
                        showError("The selected choice is invalid. Reload the form and try again.");
                        return;
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    createAssignment(body, dialog);
                }));
        dialog.show();
    }

    private void createAssignment(Map<String, Object> body, AlertDialog dialog) {
        api.createDepartmentHeadAssignment(token, body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                if (!response.isSuccessful()) {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    showRequestError(apiError(response, "Unable to assign lecturer."));
                    return;
                }
                dialog.dismiss();
                Toast.makeText(DepartmentHeadAssignmentListActivity.this,
                        "Lecturer assigned successfully.", Toast.LENGTH_SHORT).show();
                refreshRows();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                showError("Network error. The lecturer was not assigned.");
            }
        });
    }

    private void removeAssignment(int id) {
        api.deleteDepartmentHeadAssignment(token, id).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(DepartmentHeadAssignmentListActivity.this,
                            "Assignment removed.", Toast.LENGTH_SHORT).show();
                    refreshRows();
                } else {
                    showError(apiError(response, "Unable to remove assignment."));
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                showError("Network error. The assignment was not removed.");
            }
        });
    }

    private void refreshRows() {
        rows.clear();
        page = 1;
        loadRows();
    }

    private void showRequestError(String message) {
        showError(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private List<Map<String, Object>> activeOptions(Object raw, String statusKey) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> option : optionList(raw)) {
            Object value = option.get(statusKey);
            boolean active = "account_active".equals(statusKey)
                    ? Boolean.TRUE.equals(value)
                    : "ACTIVE".equals(String.valueOf(value));
            if (active) result.add(option);
        }
        return result;
    }

    private List<Map<String, Object>> availableSemesters(Object raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> option : optionList(raw)) {
            String status = String.valueOf(option.get("status"));
            if ("ACTIVE".equals(status) || "UPCOMING".equals(status)) result.add(option);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> optionList(Object raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (!(raw instanceof List)) return result;
        for (Object item : (List<?>) raw) {
            if (item instanceof Map) result.add((Map<String, Object>) item);
        }
        return result;
    }

    private static String semesterLabel(Map<String, Object> option) {
        return value(option.get("name")) + " - " + value(option.get("academic_year"));
    }

    private static String value(Object object) {
        return object == null ? "" : String.valueOf(object);
    }

    private String apiError(Response<?> response, String fallback) {
        if (response.errorBody() == null) return fallback;
        try {
            JSONObject errors = new JSONObject(response.errorBody().string());
            if (errors.has("detail")) return errors.optString("detail", fallback);
            java.util.Iterator<String> keys = errors.keys();
            if (keys.hasNext()) {
                String key = keys.next();
                return key + ": " + errors.optString(key, fallback);
            }
        } catch (IOException | JSONException ignored) {
            return fallback;
        }
        return fallback;
    }
}
