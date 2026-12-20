package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.dbu.attendance_managment.api.ApiService;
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

public class DepartmentHeadEnrollmentListActivity extends DepartmentHeadBaseListActivity {
    @Override
    protected String getListTitle() {
        return "Student course enrollment";
    }

    @Override
    protected Call<Map<String, Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadEnrollments(token, page, pageSize, search);
    }

    @Override
    protected Class<?> getCreateActivity() {
        return DepartmentHeadEnrollmentListActivity.class;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        searchView.setHint("Search student, DBU ID, course or semester");
        ((TextView) findViewById(R.id.btnDepartmentListCreate)).setText("Enroll student");
        findViewById(R.id.btnDepartmentListCreate).setVisibility(View.VISIBLE);
        findViewById(R.id.btnDepartmentListCreate).setOnClickListener(v -> loadEnrollmentOptions());
    }

    @Override
    protected void onRecordSelected(Map<String, Object> record) {
        String details = "Student: " + value(record.get("student_name"))
                + "\nDBU ID: " + value(record.get("student_university_id"))
                + "\nProgram: " + value(record.get("program"), "Not assigned")
                + "\nCourse: " + value(record.get("course_code")) + " - "
                + value(record.get("course_title"))
                + "\nSemester: " + value(record.get("semester_label"))
                + "\nStatus: " + value(record.get("status"));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Enrollment details")
                .setMessage(details)
                .setPositiveButton("Close", null)
                .show();
    }

    private void loadEnrollmentOptions() {
        progressBar.setVisibility(View.VISIBLE);
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load student, course and semester choices.");
                    return;
                }
                List<Map<String, Object>> students = activeStudents(
                        response.body().get("students"));
                List<Map<String, Object>> courses = activeCourses(
                        response.body().get("courses"));
                List<Map<String, Object>> semesters = availableSemesters(
                        response.body().get("semesters"));
                if (students.isEmpty() || courses.isEmpty() || semesters.isEmpty()) {
                    showError("Add an active department student, course and available semester before enrolling.");
                    return;
                }
                showEnrollmentDialog(students, courses, semesters);
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                progressBar.setVisibility(View.GONE);
                showError("Network error while loading enrollment choices.");
            }
        });
    }

    private void showEnrollmentDialog(List<Map<String, Object>> students,
                                      List<Map<String, Object>> courses,
                                      List<Map<String, Object>> semesters) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int sidePadding = dp(24);
        form.setPadding(sidePadding, dp(8), sidePadding, dp(4));

        DepartmentHeadDropdownField studentField = DepartmentHeadDropdownField.add(
                this, form, "Student", "Search by name or DBU ID", students,
                option -> studentLabel(option));
        TextView studentDetails = detailText();
        form.addView(studentDetails);
        studentField.setOnSelectionChanged(option -> {
            studentDetails.setText("Program: " + value(option.get("program"), "Not assigned")
                    + "\nDepartment: " + value(option.get("department"), "Unavailable"));
            studentDetails.setVisibility(View.VISIBLE);
        });

        DepartmentHeadDropdownField courseField = DepartmentHeadDropdownField.add(
                this, form, "Course", "Search by course code or title", courses,
                option -> value(option.get("code")) + " - " + value(option.get("title")));
        TextView courseDetails = detailText();
        form.addView(courseDetails);
        studentField.setOnSelectionChanged(student -> {
            String programId = value(student.get("program_id"));
            List<Map<String, Object>> eligibleCourses = new ArrayList<>();
            for (Map<String, Object> course : courses) {
                String courseProgramId = value(course.get("program_id"));
                if (courseProgramId.isEmpty() || courseProgramId.equals(programId)) {
                    eligibleCourses.add(course);
                }
            }
            courseField.setOptions(eligibleCourses,
                    option -> value(option.get("code")) + " - " + value(option.get("title")));
            courseDetails.setVisibility(View.GONE);
            if (eligibleCourses.isEmpty()) {
                courseField.setError("No department courses match this student's program.");
            }
        });
        courseField.setOnSelectionChanged(option -> {
            courseDetails.setText("Program: " + value(option.get("program"), "Department-wide")
                    + "\nCourse status: " + value(option.get("status"), "ACTIVE"));
            courseDetails.setVisibility(View.VISIBLE);
        });

        DepartmentHeadDropdownField semesterField = DepartmentHeadDropdownField.add(
                this, form, "Academic semester", "Choose an active or upcoming semester",
                semesters, DepartmentHeadEnrollmentListActivity::semesterLabel);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Enroll student in course")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Review enrollment", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> reviewEnrollment(
                        studentField, courseField, semesterField, dialog)));
        dialog.show();
    }

    private void reviewEnrollment(DepartmentHeadDropdownField studentField,
                                  DepartmentHeadDropdownField courseField,
                                  DepartmentHeadDropdownField semesterField,
                                  AlertDialog formDialog) {
        boolean valid = true;
        if (!studentField.hasSelection()) {
            studentField.setError("Select a student from the list.");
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

        Map<String, Object> student = studentField.getSelectedOption();
        Map<String, Object> course = courseField.getSelectedOption();
        Map<String, Object> semester = semesterField.getSelectedOption();
        if (studentField.getSelectedId() <= 0 || courseField.getSelectedId() <= 0
                || semesterField.getSelectedId() <= 0) {
            showError("The selected choice is invalid. Reload the form and try again.");
            return;
        }
        Map<String, Object> body = new HashMap<>();
        body.put("student", studentField.getSelectedId());
        body.put("course", courseField.getSelectedId());
        body.put("semester", semesterField.getSelectedId());
        body.put("academic_year", semester.get("academic_year"));

        String review = "Student: " + studentLabel(student)
                + "\nProgram: " + value(student.get("program"), "Not assigned")
                + "\nDepartment: " + value(student.get("department"), "Unavailable")
                + "\n\nCourse: " + value(course.get("code")) + " - "
                + value(course.get("title"))
                + "\nCourse program: " + value(course.get("program"), "Department-wide")
                + "\n\nSemester: " + semesterLabel(semester);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Confirm enrollment")
                .setMessage(review)
                .setNegativeButton("Back", null)
                .setPositiveButton("Confirm enrollment",
                        (confirmation, which) -> createEnrollment(body, formDialog))
                .show();
    }

    private void createEnrollment(Map<String, Object> body, AlertDialog formDialog) {
        progressBar.setVisibility(View.VISIBLE);
        formDialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        api.createDepartmentHeadEnrollment(token, body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful()) {
                    formDialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    showRequestError(apiError(response, "Unable to enroll the student."));
                    return;
                }
                formDialog.dismiss();
                Toast.makeText(DepartmentHeadEnrollmentListActivity.this,
                        "Student enrolled successfully.", Toast.LENGTH_SHORT).show();
                refreshRows();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                progressBar.setVisibility(View.GONE);
                formDialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                showError("Network error. The student was not enrolled.");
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

    private List<Map<String, Object>> activeStudents(Object raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> option : optionList(raw)) {
            if ("ACTIVE".equals(String.valueOf(option.get("status")))
                    && Boolean.TRUE.equals(option.get("account_active"))) {
                result.add(option);
            }
        }
        return result;
    }

    private List<Map<String, Object>> activeCourses(Object raw) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> option : optionList(raw)) {
            if ("ACTIVE".equals(String.valueOf(option.get("status")))) result.add(option);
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

    private TextView detailText() {
        TextView details = new TextView(this);
        details.setTextColor(ContextCompat.getColor(this, R.color.ink_secondary));
        details.setTextSize(13);
        details.setPadding(dp(8), 0, dp(8), dp(4));
        details.setVisibility(View.GONE);
        return details;
    }

    private String studentLabel(Map<String, Object> student) {
        return value(student.get("name")) + " | " + value(student.get("university_id"));
    }

    private static String semesterLabel(Map<String, Object> semester) {
        return value(semester.get("name")) + " - " + value(semester.get("academic_year"));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String value(Object object) {
        return object == null ? "" : String.valueOf(object);
    }

    private static String value(Object object, String fallback) {
        return object == null || String.valueOf(object).trim().isEmpty()
                ? fallback : String.valueOf(object);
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
