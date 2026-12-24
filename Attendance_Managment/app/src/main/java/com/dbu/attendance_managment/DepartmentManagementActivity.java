package com.dbu.attendance_managment;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AcademicModels;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentManagementActivity extends AppCompatActivity {
    private final List<AcademicModels.Department> departments = new ArrayList<>();
    private TokenManager tokenManager;
    private DepartmentAdapter adapter;
    private ProgressBar progress;
    private TextView error;
    private TextView empty;
    private TextView count;
    private TextInputEditText search;
    private AutoCompleteTextView statusFilter;
    private Call<List<AcademicModels.Department>> listCall;
    private Call<Map<String, Object>> saveCall;
    private Call<Void> deleteCall;
    private String selectedStatus;
    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_departments);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAdminDepartments);
        error = findViewById(R.id.tvAdminDepartmentsError);
        empty = findViewById(R.id.tvAdminDepartmentsEmpty);
        count = findViewById(R.id.tvAdminDepartmentsCount);
        search = findViewById(R.id.etAdminDepartmentSearch);
        statusFilter = findViewById(R.id.actAdminDepartmentStatus);

        RecyclerView list = findViewById(R.id.rvAdminDepartments);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DepartmentAdapter(this::showDepartmentForm);
        list.setAdapter(adapter);

        findViewById(R.id.btnAdminDepartmentBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdminDepartmentAdd).setOnClickListener(v -> showDepartmentForm(null));
        findViewById(R.id.btnAdminDepartmentSearch).setOnClickListener(v -> loadDepartments());
        search.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                loadDepartments();
                return true;
            }
            return false;
        });
        bindStatusFilter();
        loadDepartments();
    }

    private void bindStatusFilter() {
        String[] statuses = {"All statuses", "Active", "Inactive"};
        statusFilter.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, statuses));
        statusFilter.setText(statuses[0], false);
        statusFilter.setOnItemClickListener((parent, view, position, id) -> {
            String value = String.valueOf(parent.getItemAtPosition(position));
            selectedStatus = "Active".equals(value) ? "ACTIVE"
                    : "Inactive".equals(value) ? "INACTIVE" : null;
            showFilteredDepartments();
        });
    }

    private void loadDepartments() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        String query = search.getText() == null ? "" : search.getText().toString().trim();
        if (listCall != null) listCall.cancel();
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        empty.setVisibility(View.GONE);
        listCall = RetrofitClient.getApiService(this)
                .searchAdminDepartments("Bearer " + access, query);
        listCall.enqueue(new Callback<List<AcademicModels.Department>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Department>> call,
                                   Response<List<AcademicModels.Department>> response) {
                if (call.isCanceled() || isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(DepartmentManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    showError(apiError(response));
                    return;
                }
                departments.clear();
                departments.addAll(response.body());
                showFilteredDepartments();
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Department>> call, Throwable t) {
                if (call.isCanceled() || isFinishing()) return;
                progress.setVisibility(View.GONE);
                showError("Network error while loading departments. Check the connection and retry.");
            }
        });
    }

    private void showFilteredDepartments() {
        List<AcademicModels.Department> filtered = new ArrayList<>();
        for (AcademicModels.Department department : departments) {
            if (selectedStatus == null || selectedStatus.equalsIgnoreCase(department.status)) {
                filtered.add(department);
            }
        }
        adapter.submitList(filtered);
        count.setText(filtered.size() == 1
                ? "1 department" : filtered.size() + " departments");
        empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (filtered.isEmpty()) {
            empty.setText(departments.isEmpty()
                    ? "No departments found. Add one to get started."
                    : "No departments match this status filter.");
        }
    }

    private void showDepartmentForm(AcademicModels.Department department) {
        boolean editing = department != null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        form.setPadding(padding, dp(8), padding, 0);

        TextView idInformation = new TextView(this);
        idInformation.setText(editing
                ? "System-generated department ID: " + department.id
                : "Department ID is generated automatically when the department is saved.");
        idInformation.setGravity(Gravity.START);
        idInformation.setPadding(0, 0, 0, dp(12));
        form.addView(idInformation);

        TextInputEditText name = addTextField(form, "Department name", false);
        TextInputEditText code = addTextField(form, "Department code", false);
        TextInputEditText description = addTextField(form, "Description (optional)", true);
        TextInputLayout statusLayout = new TextInputLayout(this);
        statusLayout.setHint("Department status");
        statusLayout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        AutoCompleteTextView status = new AutoCompleteTextView(this);
        status.setInputType(android.text.InputType.TYPE_NULL);
        status.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1,
                new String[]{"Active", "Inactive"}));
        statusLayout.addView(status);
        form.addView(statusLayout);

        TextView formError = new TextView(this);
        formError.setTextColor(getColor(R.color.status_error));
        formError.setVisibility(View.GONE);
        form.addView(formError);

        if (editing) {
            name.setText(department.name);
            code.setText(department.code);
            description.setText(department.description);
            status.setText("INACTIVE".equalsIgnoreCase(department.status)
                    ? "Inactive" : "Active", false);
        } else {
            status.setText("Active", false);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(editing ? "Edit department" : "Create department")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(editing ? "Save changes" : "Create", null);
        if (editing) builder.setNeutralButton("Delete", null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> {
            if (editing) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        confirmDeleteDepartment(department, dialog, formError));
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String departmentName = text(name);
                String departmentCode = text(code);
                if (departmentName.isEmpty()) {
                    formError.setText("Enter a department name.");
                    formError.setVisibility(View.VISIBLE);
                    return;
                }
                if (departmentCode.isEmpty()) {
                    formError.setText("Enter a department code.");
                    formError.setVisibility(View.VISIBLE);
                    return;
                }
                String statusValue = "Inactive".contentEquals(status.getText())
                        ? "INACTIVE" : "ACTIVE";
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("name", departmentName);
                body.put("code", departmentCode.toUpperCase(java.util.Locale.ROOT));
                body.put("description", text(description));
                body.put("status", statusValue);
                Runnable save = () -> saveDepartment(department, body, dialog, formError);
                if (editing && !statusValue.equalsIgnoreCase(department.status)) {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Change department status?")
                            .setMessage("Set this department to "
                                    + ("ACTIVE".equals(statusValue) ? "Active" : "Inactive") + "?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Confirm", (confirmation, which) -> save.run())
                            .show();
                } else {
                    save.run();
                }
            });
        });
        dialog.show();
    }

    private TextInputEditText addTextField(LinearLayout parent, String hint, boolean multiline) {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint(hint);
        TextInputEditText input = new TextInputEditText(this);
        input.setSingleLine(!multiline);
        if (multiline) {
            input.setMinLines(3);
            input.setGravity(Gravity.TOP | Gravity.START);
        }
        inputLayout.addView(input);
        parent.addView(inputLayout);
        return input;
    }

    private void saveDepartment(AcademicModels.Department department,
                                Map<String, Object> body,
                                AlertDialog dialog,
                                TextView formError) {
        if (submitting) return;
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        submitting = true;
        formError.setVisibility(View.GONE);
        Button saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        saveButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        if (department == null) {
            saveCall = RetrofitClient.getApiService(this)
                    .createDepartment("Bearer " + access, body);
        } else {
            saveCall = RetrofitClient.getApiService(this)
                    .patchDepartment("Bearer " + access, department.id, body);
        }
        saveCall.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                submitting = false;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(DepartmentManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    formError.setText(apiError(response));
                    formError.setVisibility(View.VISIBLE);
                    saveButton.setEnabled(true);
                    return;
                }
                dialog.dismiss();
                Object generatedId = response.body() == null
                        ? null : response.body().get("id");
                String message = department == null
                        ? "Department created. ID generated by server"
                        + (generatedId == null ? "." : ": " + generatedId(generatedId) + ".")
                        : "Department updated.";
                Toast.makeText(DepartmentManagementActivity.this, message, Toast.LENGTH_LONG).show();
                loadDepartments();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                submitting = false;
                progress.setVisibility(View.GONE);
                if (call.isCanceled()) return;
                formError.setText("Network error. The department was not saved.");
                formError.setVisibility(View.VISIBLE);
                saveButton.setEnabled(true);
            }
        });
    }

    private String generatedId(Object value) {
        return value instanceof Number
                ? String.valueOf(((Number) value).longValue()) : String.valueOf(value);
    }

    private void confirmDeleteDepartment(AcademicModels.Department department,
                                         AlertDialog formDialog,
                                         TextView formError) {
        if (submitting) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete department?")
                .setMessage("Deletion is blocked when academic records reference this department. "
                        + "In that case, set its status to Inactive instead.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        deleteDepartment(department, formDialog, formError))
                .show();
    }

    private void deleteDepartment(AcademicModels.Department department,
                                  AlertDialog formDialog,
                                  TextView formError) {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        submitting = true;
        progress.setVisibility(View.VISIBLE);
        deleteCall = RetrofitClient.getApiService(this)
                .deleteAcademic("Bearer " + access, "departments", department.id);
        deleteCall.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                submitting = false;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(DepartmentManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    formError.setText(apiError(response));
                    formError.setVisibility(View.VISIBLE);
                    return;
                }
                formDialog.dismiss();
                Toast.makeText(DepartmentManagementActivity.this,
                        "Department deleted.", Toast.LENGTH_SHORT).show();
                loadDepartments();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                submitting = false;
                progress.setVisibility(View.GONE);
                if (call.isCanceled()) return;
                formError.setText("Network error. The department was not deleted.");
                formError.setVisibility(View.VISIBLE);
            }
        });
    }

    private String apiError(Response<?> response) {
        if (response.errorBody() == null) {
            return "Request failed (HTTP " + response.code() + ").";
        }
        try {
            JSONObject body = new JSONObject(response.errorBody().string());
            java.util.Iterator<String> keys = body.keys();
            StringBuilder details = new StringBuilder();
            while (keys.hasNext()) {
                String key = keys.next();
                if (details.length() > 0) details.append('\n');
                details.append(key).append(": ").append(body.opt(key));
            }
            return TextUtils.isEmpty(details) ? "Request failed (HTTP " + response.code() + ")."
                    : details.toString();
        } catch (IOException | JSONException exception) {
            return "Request failed (HTTP " + response.code() + ").";
        }
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    private String text(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) listCall.cancel();
        if (saveCall != null) saveCall.cancel();
        if (deleteCall != null) deleteCall.cancel();
        super.onDestroy();
    }
}
