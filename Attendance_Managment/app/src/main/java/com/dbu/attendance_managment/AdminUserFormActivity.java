package com.dbu.attendance_managment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.auth.UniversityIdValidator;
import com.dbu.attendance_managment.models.AcademicModels;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminUserFormActivity extends AppCompatActivity {
    private final Map<String, String> departmentIds = new LinkedHashMap<>();
    private final Map<String, String> programIds = new LinkedHashMap<>();
    private TokenManager tokenManager;
    private AutoCompleteTextView roleView;
    private AutoCompleteTextView departmentView;
    private AutoCompleteTextView programView;
    private TextInputLayout departmentLayout;
    private TextInputLayout programLayout;
    private TextInputEditText firstName;
    private TextInputEditText lastName;
    private TextInputEditText universityId;
    private TextInputEditText email;
    private TextInputEditText phone;
    private TextView title;
    private TextView roleHelp;
    private TextView error;
    private ProgressBar progress;
    private int userId;
    private String selectedRole;
    private String selectedDepartmentId;
    private String selectedProgramId;
    private User editingUser;
    private boolean departmentsLoaded;
    private boolean programsLoading;
    private boolean programOptionsLoaded;
    private boolean submitting;
    private Call<List<AcademicModels.Program>> programsCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_user_form);
        tokenManager = new TokenManager(this);
        userId = getIntent().getIntExtra("user_id", 0);
        title = findViewById(R.id.tvAdminUserFormTitle);
        roleHelp = findViewById(R.id.tvAdminUserRoleHelp);
        error = findViewById(R.id.tvAdminUserFormError);
        progress = findViewById(R.id.progressAdminUserForm);
        roleView = findViewById(R.id.actAdminUserFormRole);
        departmentView = findViewById(R.id.actAdminUserFormDepartment);
        programView = findViewById(R.id.actAdminUserFormProgram);
        departmentLayout = findViewById(R.id.tilAdminUserDepartment);
        programLayout = findViewById(R.id.tilAdminUserProgram);
        firstName = findViewById(R.id.etAdminUserFirstName);
        lastName = findViewById(R.id.etAdminUserLastName);
        universityId = findViewById(R.id.etAdminUserUniversityId);
        email = findViewById(R.id.etAdminUserEmail);
        phone = findViewById(R.id.etAdminUserPhone);
        bindSelectionValidation();

        title.setText(userId > 0 ? "Edit user" : "Create user");
        findViewById(R.id.btnAdminUserFormCancel).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdminUserFormSave).setOnClickListener(v -> submit());
        bindRoles();
        findViewById(R.id.btnAdminUserFormSave).setEnabled(false);
        loadDepartments();
    }

    private void bindRoles() {
        List<String> labels = new ArrayList<>();
        labels.add("Select role");
        for (String label : AdminUserRoles.labels()) labels.add(label);
        roleView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        roleView.setThreshold(1);
        roleView.setText(labels.get(0), false);
        roleView.setOnItemClickListener((parent, view, position, id) -> {
            String label = String.valueOf(parent.getItemAtPosition(position));
            String role = AdminUserRoles.backendValue(label);
            if (role != null) {
                setRole(role, true);
            } else {
                selectedRole = null;
                departmentLayout.setVisibility(View.GONE);
                programLayout.setVisibility(View.GONE);
                selectedDepartmentId = null;
                selectedProgramId = null;
                departmentView.setText("Select department", false);
                programView.setText("Select a department first", false);
                programOptionsLoaded = false;
                programsLoading = false;
                if (programsCall != null) programsCall.cancel();
                progress.setVisibility(submitting ? View.VISIBLE : View.GONE);
                updateSaveEnabled();
            }
        });
    }

    private void loadDepartments() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        departmentView.setEnabled(false);
        departmentView.setText("Loading departments...", false);
        RetrofitClient.getApiService(this).getDepartments("Bearer " + access)
                .enqueue(new Callback<List<AcademicModels.Department>>() {
                    @Override
                    public void onResponse(Call<List<AcademicModels.Department>> call,
                                           Response<List<AcademicModels.Department>> response) {
                        if (response.code() == 401) {
                            AuthHelper.logout(AdminUserFormActivity.this, tokenManager);
                            return;
                        }
                        if (!response.isSuccessful() || response.body() == null) {
                            departmentView.setText("Departments unavailable", false);
                            showError("Could not load departments. Check your connection and retry.");
                            progress.setVisibility(View.GONE);
                            if (userId > 0) loadUser();
                            return;
                        }
                        departmentIds.clear();
                        List<String> labels = new ArrayList<>();
                        labels.add("Select department");
                        departmentIds.put(labels.get(0), "");
                        for (AcademicModels.Department department : response.body()) {
                            String label = department.name;
                            labels.add(label);
                            departmentIds.put(label, String.valueOf(department.id));
                        }
                        departmentView.setAdapter(new ArrayAdapter<>(
                                AdminUserFormActivity.this, android.R.layout.simple_list_item_1, labels));
                        departmentView.setThreshold(1);
                        departmentView.setEnabled(!response.body().isEmpty());
                        if (response.body().isEmpty()) {
                            departmentView.setText("No departments available", false);
                        } else {
                            departmentView.setText(labels.get(0), false);
                        }
                        departmentView.setOnItemClickListener((parent, view, position, id) ->
                                onDepartmentSelected(String.valueOf(parent.getItemAtPosition(position))));
                        departmentsLoaded = true;
                        if (userId > 0) loadUser();
                        else {
                            progress.setVisibility(View.GONE);
                            updateSaveEnabled();
                        }
                    }

                    @Override
                    public void onFailure(Call<List<AcademicModels.Department>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        departmentView.setEnabled(false);
                        departmentView.setText("Departments unavailable", false);
                        showError("Network error while loading departments.");
                        if (userId > 0) loadUser();
                    }
                });
    }

    private void bindSelectionValidation() {
        departmentView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable value) {
                if (selectedDepartmentId == null) return;
                String selectedLabel = labelForId(departmentIds, selectedDepartmentId);
                if (selectedLabel != null && selectedLabel.contentEquals(value)) return;
                selectedDepartmentId = null;
                selectedProgramId = null;
                programOptionsLoaded = false;
                if (AdminUserRoles.supportsProgram(selectedRole)) {
                    if (programsCall != null) programsCall.cancel();
                    programsLoading = false;
                    programView.setText("Select a department first", false);
                    programView.setEnabled(false);
                }
                updateSaveEnabled();
            }
        });
        programView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable value) {
                if (selectedProgramId == null) return;
                String selectedLabel = labelForId(programIds, selectedProgramId);
                if (selectedLabel != null && selectedLabel.contentEquals(value)) return;
                selectedProgramId = null;
            }
        });
    }

    private void loadUser() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        RetrofitClient.getApiService(this).getAdminUser("Bearer " + access, userId)
                .enqueue(new Callback<User>() {
                    @Override
                    public void onResponse(Call<User> call, Response<User> response) {
                        progress.setVisibility(View.GONE);
                        if (response.code() == 401) {
                            AuthHelper.logout(AdminUserFormActivity.this, tokenManager);
                            return;
                        }
                        if (!response.isSuccessful() || response.body() == null) {
                            showError(apiError(response));
                            return;
                        }
                        editingUser = response.body();
                        firstName.setText(editingUser.getFirstName());
                        lastName.setText(editingUser.getLastName());
                        universityId.setText(editingUser.getUniversityId());
                        universityId.setEnabled(false);
                        email.setText(editingUser.getEmail());
                        phone.setText(editingUser.getPhoneNumber());
                        roleView.setText(AdminUserRoles.displayLabel(editingUser.getRole()), false);
                        roleView.setEnabled(false);
                        roleHelp.setVisibility(View.VISIBLE);
                        setRole(editingUser.getRole(), false);
                        Integer departmentId = editingUser.getDepartmentId();
                        if (departmentId != null) {
                            setDepartmentSelection(String.valueOf(departmentId));
                        }
                        if (AdminUserRoles.supportsProgram(selectedRole)) {
                            loadPrograms(selectedDepartmentId,
                                    editingUser.getProgramId() == null ? null
                                            : String.valueOf(editingUser.getProgramId()));
                        }
                        updateSaveEnabled();
                    }

                    @Override
                    public void onFailure(Call<User> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        showError("Network error while loading user details.");
                    }
                });
    }

    private void setRole(String role, boolean clearIrrelevantValues) {
        String previousRole = selectedRole;
        selectedRole = role;
        roleView.setText(AdminUserRoles.displayLabel(role), false);
        boolean needsDepartment = AdminUserRoles.requiresDepartment(role);
        boolean supportsProgram = AdminUserRoles.supportsProgram(role);
        departmentLayout.setVisibility(needsDepartment ? View.VISIBLE : View.GONE);
        programLayout.setVisibility(supportsProgram ? View.VISIBLE : View.GONE);
        if (clearIrrelevantValues && !needsDepartment) {
            selectedDepartmentId = null;
            departmentView.setText("Select department", false);
            selectedProgramId = null;
            programView.setText("Select a department first", false);
            programView.setEnabled(false);
        }
        if (clearIrrelevantValues && !supportsProgram) {
            selectedProgramId = null;
            programView.setText("Program not applicable", false);
            programView.setEnabled(false);
            programOptionsLoaded = false;
            programsLoading = false;
            if (programsCall != null) programsCall.cancel();
            progress.setVisibility(submitting ? View.VISIBLE : View.GONE);
        }
        if (supportsProgram && selectedDepartmentId != null
                && (previousRole == null || !AdminUserRoles.supportsProgram(previousRole))) {
            loadPrograms(selectedDepartmentId, null);
        }
        updateSaveEnabled();
    }

    private void onDepartmentSelected(String label) {
        selectedDepartmentId = departmentIds.get(label);
        if (selectedDepartmentId == null || selectedDepartmentId.isEmpty()) {
            selectedDepartmentId = null;
            selectedProgramId = null;
            programView.setText("Select a department first", false);
            programView.setEnabled(false);
            programsLoading = false;
            programOptionsLoaded = false;
            updateSaveEnabled();
            return;
        }
        selectedProgramId = null;
        programIds.clear();
        programOptionsLoaded = false;
        programView.setText("Loading programs...", false);
        programView.setEnabled(false);
        if (AdminUserRoles.supportsProgram(selectedRole)) loadPrograms(selectedDepartmentId, null);
        updateSaveEnabled();
    }

    private void loadPrograms(String departmentId, String selectedId) {
        if (departmentId == null) {
            programsLoading = false;
            programView.setEnabled(false);
            programView.setText("Select a department first", false);
            updateSaveEnabled();
            return;
        }
        String access = tokenManager.getAccessToken();
        if (access == null) return;
        if (programsCall != null) programsCall.cancel();
        progress.setVisibility(View.VISIBLE);
        programsLoading = true;
        programOptionsLoaded = false;
        updateSaveEnabled();
        programView.setEnabled(false);
        programsCall = RetrofitClient.getApiService(this)
                .getPrograms("Bearer " + access, departmentId);
        programsCall.enqueue(new Callback<List<AcademicModels.Program>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Program>> call,
                                   Response<List<AcademicModels.Program>> response) {
                if (call.isCanceled()) return;
                progress.setVisibility(View.GONE);
                programsLoading = false;
                if (response.code() == 401) {
                    AuthHelper.logout(AdminUserFormActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    programView.setText("Programs unavailable", false);
                    showError("Could not load programs for the selected department.");
                    updateSaveEnabled();
                    return;
                }
                programOptionsLoaded = true;
                programIds.clear();
                List<String> labels = new ArrayList<>();
                labels.add("No program selected");
                programIds.put(labels.get(0), "");
                for (AcademicModels.Program program : response.body()) {
                    String label = program.name + " (" + program.code + ")";
                    labels.add(label);
                    programIds.put(label, String.valueOf(program.id));
                }
                programView.setAdapter(new ArrayAdapter<>(
                        AdminUserFormActivity.this, android.R.layout.simple_list_item_1, labels));
                programView.setThreshold(1);
                programView.setEnabled(true);
                if (response.body().isEmpty()) {
                    programView.setText("No programs available", false);
                    selectedProgramId = null;
                } else {
                    String chosen = labelForId(programIds, selectedId);
                    programView.setText(chosen == null ? labels.get(0) : chosen, false);
                    selectedProgramId = chosen == null || selectedId == null || selectedId.isEmpty()
                            ? null : selectedId;
                }
                programView.setOnItemClickListener((parent, view, position, id) -> {
                    String selected = String.valueOf(parent.getItemAtPosition(position));
                    String value = programIds.get(selected);
                    selectedProgramId = value == null || value.isEmpty() ? null : value;
                });
                updateSaveEnabled();
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Program>> call, Throwable t) {
                if (call.isCanceled()) return;
                progress.setVisibility(View.GONE);
                programsLoading = false;
                programView.setEnabled(false);
                programView.setText("Programs unavailable", false);
                showError("Network error while loading programs.");
                updateSaveEnabled();
            }
        });
    }

    private String labelForId(Map<String, String> values, String id) {
        if (id == null) return null;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (id.equals(entry.getValue())) return entry.getKey();
        }
        return null;
    }

    private void setDepartmentSelection(String id) {
        String label = labelForId(departmentIds, id);
        if (label == null) {
            showError("The user's department is not available. Select a valid department.");
            return;
        }
        selectedDepartmentId = id;
        departmentView.setText(label, false);
    }

    private void submit() {
        if (submitting) return;
        error.setVisibility(View.GONE);
        String role = selectedRole;
        String id = value(universityId);
        String first = value(firstName);
        String last = value(lastName);
        String mail = value(email);
        if (role == null || AdminUserRoles.backendValue(AdminUserRoles.displayLabel(role)) == null) {
            showError("Select a role.");
            return;
        }
        if (userId == 0) {
            String idError = UniversityIdValidator.getValidationMessage(id);
            if (idError != null) {
                showError(idError);
                return;
            }
        }
        if (first.isEmpty() || last.isEmpty()) {
            showError("First and last name are required.");
            return;
        }
        if (!mail.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
            showError("Enter a valid email address.");
            return;
        }
        if (AdminUserRoles.requiresDepartment(role)
                && (selectedDepartmentId == null || selectedDepartmentId.isEmpty())) {
            showError("Select a department from the list.");
            return;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("first_name", first);
        body.put("last_name", last);
        body.put("email", mail);
        body.put("phone_number", value(phone));
        if (userId == 0) {
            body.put("university_id", id.trim().toUpperCase(java.util.Locale.ROOT));
            body.put("role", role);
        }
        if (AdminUserRoles.requiresDepartment(role)) {
            body.put("department_id", Integer.parseInt(selectedDepartmentId));
        }
        if (AdminUserRoles.supportsProgram(role)) {
            if (!programOptionsLoaded) {
                showError("Program options are unavailable. Reload them before saving.");
                return;
            }
            body.put("program_id", selectedProgramId == null
                    ? null : Integer.parseInt(selectedProgramId));
        }
        save(body);
    }

    private void save(Map<String, Object> body) {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        submitting = true;
        updateSaveEnabled();
        progress.setVisibility(View.VISIBLE);
        if (userId > 0) {
            RetrofitClient.getApiService(this).patchAdminUser("Bearer " + access, userId, body)
                    .enqueue(new Callback<User>() {
                        @Override
                        public void onResponse(Call<User> call, Response<User> response) {
                            completeSave();
                            if (response.code() == 401) {
                                AuthHelper.logout(AdminUserFormActivity.this, tokenManager);
                            } else if (!response.isSuccessful()) {
                                showError(apiError(response));
                            } else {
                                setResult(RESULT_OK);
                                Toast.makeText(AdminUserFormActivity.this, "User updated.", Toast.LENGTH_SHORT).show();
                                finish();
                            }
                        }

                        @Override
                        public void onFailure(Call<User> call, Throwable t) {
                            completeSave();
                            showError("Network error. The user was not updated.");
                        }
                    });
        } else {
            RetrofitClient.getApiService(this).provisionAdminUser("Bearer " + access, body)
                    .enqueue(new Callback<Map<String, Object>>() {
                        @Override
                        public void onResponse(Call<Map<String, Object>> call,
                                               Response<Map<String, Object>> response) {
                            completeSave();
                            if (response.code() == 401) {
                                AuthHelper.logout(AdminUserFormActivity.this, tokenManager);
                            } else if (!response.isSuccessful() || response.body() == null) {
                                showError(apiError(response));
                            } else {
                                setResult(RESULT_OK);
                                showCreatedCredentials(response.body());
                            }
                        }

                        @Override
                        public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                            completeSave();
                            showError("Network error. The account was not created.");
                        }
                    });
        }
    }

    private void showCreatedCredentials(Map<String, Object> body) {
        String username = String.valueOf(body.get("generated_username"));
        String password = String.valueOf(body.get("temporary_password"));
        String message = "Username: " + username + "\nTemporary password: " + password
                + "\n\nThe user must change this password at first login. Save it securely now.";
        new MaterialAlertDialogBuilder(this)
                .setTitle("Account created")
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton("Done", (dialog, which) -> finish())
                .show();
    }

    private void completeSave() {
        submitting = false;
        progress.setVisibility(View.GONE);
        updateSaveEnabled();
    }

    private void updateSaveEnabled() {
        findViewById(R.id.btnAdminUserFormSave).setEnabled(!submitting
                && (userId == 0 || editingUser != null)
                && !programsLoading
                && (departmentsLoaded || !AdminUserRoles.requiresDepartment(selectedRole)));
    }

    private String apiError(Response<?> response) {
        if (response.errorBody() == null) return "Request failed (HTTP " + response.code() + ").";
        try {
            org.json.JSONObject body = new org.json.JSONObject(response.errorBody().string());
            java.util.Iterator<String> keys = body.keys();
            StringBuilder details = new StringBuilder();
            while (keys.hasNext()) {
                String key = keys.next();
                if (details.length() > 0) details.append('\n');
                details.append(key).append(": ").append(body.opt(key));
            }
            return details.length() == 0 ? "Request failed (HTTP " + response.code() + ")."
                    : details.toString();
        } catch (java.io.IOException | org.json.JSONException ex) {
            return "Request failed (HTTP " + response.code() + ").";
        }
    }

    private String value(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        if (programsCall != null) programsCall.cancel();
        super.onDestroy();
    }
}
