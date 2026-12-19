package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import androidx.appcompat.app.AlertDialog;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.Map;
import androidx.appcompat.app.AppCompatActivity;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AcademicModels;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AcademicManagementActivity extends AppCompatActivity {
    public static final String EXTRA_ENTITY = "extra_academic_entity";

    private TokenManager tokenManager;
    private Call<List<AcademicModels.Department>> departmentCall;
    private Call<List<AcademicModels.Course>> courseCall;
    private ProgressBar progress;
    private TextView output;
    private boolean submitting;
    private String initialEntity;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_admin_list);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAdminList);
        output = findViewById(R.id.tvAdminList);
        initialEntity = getIntent().getStringExtra(EXTRA_ENTITY);
        String title = (initialEntity != null && !initialEntity.trim().isEmpty())
                ? initialEntity + " Management"
                : "Academic Management";
        ((TextView) findViewById(R.id.tvAdminListTitle)).setText(title);
        ((EditText) findViewById(R.id.etAdminSearch)).setHint("Filter courses");
        LinearLayout root = findViewById(R.id.adminListRoot);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton create = new MaterialButton(this);
        create.setText("Create or edit");
        MaterialButton archive = new MaterialButton(this);
        archive.setText("Archive or delete");
        archive.setTextColor(getColor(R.color.ink_primary));
        archive.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(R.color.surface_card)));
        archive.setStrokeColor(android.content.res.ColorStateList.valueOf(
                getColor(R.color.border_subtle)));
        archive.setStrokeWidth(Math.round(getResources().getDisplayMetrics().density));
        actions.setPadding(0, 8, 0, 8);
        create.setOnClickListener(v -> showRecordDialog(false));
        archive.setOnClickListener(v -> showArchiveDialog());
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        actionParams.setMargins(0, 0, 8, 0);
        actions.addView(create, actionParams);
        actions.addView(archive, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(actions, 3);
        findViewById(R.id.btnAdminSearch).setOnClickListener(v ->
                load(((EditText) findViewById(R.id.etAdminSearch)).getText().toString().trim()));
        load("");
    }

    private void showRecordDialog(boolean unused) {
        String[] entities = {"Department", "Program", "Semester", "Course", "Classroom",
                "Schedule", "Enrollment", "Lecturer Assignment"};
        Spinner entity = new Spinner(this);
        entity.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, entities));
        if (initialEntity != null) {
            for (int i = 0; i < entities.length; i++) {
                if (entities[i].equalsIgnoreCase(initialEntity)) {
                    entity.setSelection(i);
                    break;
                }
            }
        }
        EditText id = new EditText(this); id.setHint("Record ID (leave 0 to create)");
        EditText json = new EditText(this);
        json.setHint("{... JSON fields ...}");
        json.setMinLines(6);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(48,16,48,16);
        layout.addView(entity); layout.addView(id); layout.addView(json);
        new AlertDialog.Builder(this).setTitle("Create or Edit Academic Record")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit", (d,w) -> {
                    try {
                        Type type = new TypeToken<Map<String,Object>>(){}.getType();
                        Map<String,Object> body = new Gson().fromJson(json.getText().toString(), type);
                        if (body == null || body.isEmpty()) throw new Exception();
                        int recordId = Integer.parseInt(id.getText().toString().trim());
                        submitRecord(entity.getSelectedItem().toString(), recordId, body);
                    } catch (Exception e) {
                        android.widget.Toast.makeText(this,
                                "Enter valid JSON fields and a numeric record ID", android.widget.Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void submitRecord(String entity, int id, Map<String,Object> body) {
        if (submitting) return;
        submitting = true;
        progress.setVisibility(View.VISIBLE);
        String access = tokenManager.getAccessToken();
        if (access == null) { AuthHelper.logout(this, tokenManager); return; }
        boolean creating = id == 0;
        Call<Map<String,Object>> call = null;
        switch (entity) {
            case "Department":
                call = creating ? RetrofitClient.getApiService(this).createDepartment("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchDepartment("Bearer "+access, id, body); break;
            case "Program":
                call = creating ? RetrofitClient.getApiService(this).createProgram("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchProgram("Bearer "+access, id, body); break;
            case "Semester":
                call = creating ? RetrofitClient.getApiService(this).createSemester("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchSemester("Bearer "+access, id, body); break;
            case "Course":
                call = creating ? RetrofitClient.getApiService(this).createCourse("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchCourse("Bearer "+access, id, body); break;
            case "Classroom":
                call = creating ? RetrofitClient.getApiService(this).createClassroom("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchClassroom("Bearer "+access, id, body); break;
            case "Schedule":
                call = creating ? RetrofitClient.getApiService(this).createSchedule("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchSchedule("Bearer "+access, id, body); break;
            case "Enrollment":
                call = creating ? RetrofitClient.getApiService(this).createEnrollment("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchEnrollment("Bearer "+access, id, body); break;
            case "Lecturer Assignment":
                call = creating ? RetrofitClient.getApiService(this).createAssignment("Bearer "+access, body)
                        : RetrofitClient.getApiService(this).patchAssignment("Bearer "+access, id, body); break;
        }
        if (call == null) { progress.setVisibility(View.GONE); return; }
        call.enqueue(new Callback<Map<String,Object>>() {
            @Override public void onResponse(Call<Map<String,Object>> c, Response<Map<String,Object>> r) {
                submitting = false;
                progress.setVisibility(View.GONE);
                if (r.code() == 401 || r.code() == 403) { AuthHelper.logout(AcademicManagementActivity.this, tokenManager); return; }
                if (!r.isSuccessful()) {
                    android.widget.Toast.makeText(AcademicManagementActivity.this,
                            "Validation/API error: " + r.message(), android.widget.Toast.LENGTH_LONG).show(); return;
                }
                android.widget.Toast.makeText(AcademicManagementActivity.this,
                        creating ? "Record created" : "Record updated",
                        android.widget.Toast.LENGTH_LONG).show();
                load("");
            }
            @Override public void onFailure(Call<Map<String,Object>> c, Throwable t) {
                submitting = false;
                progress.setVisibility(View.GONE);
                android.widget.Toast.makeText(AcademicManagementActivity.this,
                        "Network error: " + t.getMessage(), android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showArchiveDialog() {
        Spinner entity = new Spinner(this);
        String[] entities = {"departments","programs","semesters","courses","classrooms","schedules","enrollments","assignments"};
        entity.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, entities));
        EditText id = new EditText(this); id.setHint("Record ID");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(48,16,48,16);
        layout.addView(entity); layout.addView(id);
        new AlertDialog.Builder(this).setTitle("Confirm Destructive Delete")
                .setMessage("Prefer inactive/archive status. Delete only if no academic history references the record.")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d,w) -> {
                    try {
                        int recordId = Integer.parseInt(id.getText().toString().trim());
                        String access = tokenManager.getAccessToken();
                        RetrofitClient.getApiService(this).deleteAcademic("Bearer "+access,
                                entity.getSelectedItem().toString(), recordId)
                                .enqueue(new Callback<Void>() {
                                    @Override public void onResponse(Call<Void> c, Response<Void> r) {
                                        if (!r.isSuccessful()) {
                                            android.widget.Toast.makeText(AcademicManagementActivity.this,
                                                    "Deletion blocked or failed: " + r.message(),
                                                    android.widget.Toast.LENGTH_LONG).show(); return;
                                        }
                                        android.widget.Toast.makeText(AcademicManagementActivity.this,
                                                "Record deleted", android.widget.Toast.LENGTH_LONG).show();
                                        load("");
                                    }
                                    @Override public void onFailure(Call<Void> c, Throwable t) {
                                        android.widget.Toast.makeText(AcademicManagementActivity.this,
                                                "Network error: " + t.getMessage(), android.widget.Toast.LENGTH_LONG).show();
                                    }
                                });
                    } catch (Exception e) {
                        android.widget.Toast.makeText(this, "Numeric record ID required", android.widget.Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void load(String filter) {
        progress.setVisibility(View.VISIBLE);
        String access = tokenManager.getAccessToken();
        if (access == null) { AuthHelper.logout(this, tokenManager); return; }
        departmentCall = RetrofitClient.getApiService(this).getDepartments("Bearer " + access);
        courseCall = RetrofitClient.getApiService(this).getCourses("Bearer " + access);
        departmentCall.enqueue(new Callback<List<AcademicModels.Department>>() {
            @Override public void onResponse(Call<List<AcademicModels.Department>> c, Response<List<AcademicModels.Department>> r) {
                if (!r.isSuccessful() || r.body() == null) { loadCourses(filter, "Unable to load departments."); return; }
                StringBuilder b = new StringBuilder("Departments\n");
                for (AcademicModels.Department d : r.body()) b.append(d.code).append(" — ").append(d.name).append('\n');
                loadCourses(filter, b.toString());
            }
            @Override public void onFailure(Call<List<AcademicModels.Department>> c, Throwable t) {
                loadCourses(filter, "Unable to load departments.");
            }
        });
    }

    private void loadCourses(String filter, String prefix) {
        courseCall.enqueue(new Callback<List<AcademicModels.Course>>() {
            @Override public void onResponse(Call<List<AcademicModels.Course>> c, Response<List<AcademicModels.Course>> r) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (r.code() == 401 || r.code() == 403) { AuthHelper.logout(AcademicManagementActivity.this, tokenManager); return; }
                StringBuilder b = new StringBuilder(prefix).append("\nCourses\n");
                if (!r.isSuccessful() || r.body() == null) b.append("Unable to load courses.");
                else if (r.body().isEmpty()) b.append("No courses found.");
                else for (AcademicModels.Course course : r.body()) {
                    if (!filter.isEmpty() && !course.code.toLowerCase().contains(filter.toLowerCase())
                            && !course.title.toLowerCase().contains(filter.toLowerCase())) continue;
                    b.append(course.code).append(" — ").append(course.title)
                            .append(" (").append(course.creditHours).append(" credits)\n");
                }
                output.setText(b.toString().trim());
            }
            @Override public void onFailure(Call<List<AcademicModels.Course>> c, Throwable t) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                output.setText(prefix + "\nNetwork error: " + t.getMessage());
            }
        });
    }

    @Override protected void onDestroy() {
        if (departmentCall != null) departmentCall.cancel();
        if (courseCall != null) courseCall.cancel();
        super.onDestroy();
    }
}
