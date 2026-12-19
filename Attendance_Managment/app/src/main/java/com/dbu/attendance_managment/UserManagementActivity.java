package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AcademicModels;
import com.dbu.attendance_managment.models.AdminModels;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UserManagementActivity extends AppCompatActivity {
    private static final int PAGE_SIZE = 20;
    private final List<User> users = new ArrayList<>();
    private final Map<String, String> departmentIds = new LinkedHashMap<>();
    private final Map<String, String> programIds = new LinkedHashMap<>();
    private final Map<String, String> roleValues = new LinkedHashMap<>();
    private TokenManager tokenManager;
    private ProgressBar progress;
    private TextView error;
    private TextView empty;
    private TextView pageLabel;
    private TextInputEditText searchView;
    private AutoCompleteTextView roleView;
    private AutoCompleteTextView departmentView;
    private AutoCompleteTextView programView;
    private AutoCompleteTextView statusView;
    private AdminUserAdapter adapter;
    private ActivityResultLauncher<Intent> screenLauncher;
    private Call<AdminModels.UserPage> listCall;
    private Call<List<AcademicModels.Program>> filterProgramCall;
    private String roleFilter;
    private String departmentFilter;
    private String programFilter;
    private String activeFilter;
    private int page = 1;
    private int totalCount;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_user_management);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAdminUsers);
        error = findViewById(R.id.tvAdminUsersError);
        empty = findViewById(R.id.tvAdminUsersEmpty);
        pageLabel = findViewById(R.id.tvAdminUsersPage);
        searchView = findViewById(R.id.etAdminUserSearch);
        roleView = findViewById(R.id.actAdminUserRole);
        departmentView = findViewById(R.id.actAdminUserDepartment);
        programView = findViewById(R.id.actAdminUserProgram);
        statusView = findViewById(R.id.actAdminUserStatus);
        RecyclerView list = findViewById(R.id.rvAdminUsers);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminUserAdapter(users, this::openUser);
        list.setAdapter(adapter);
        screenLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == RESULT_OK) loadUsers(false);
                });

        bindFilterDropdowns();
        findViewById(R.id.btnAdminUserCreate).setOnClickListener(v -> {
            Intent intent = new Intent(this, AdminUserFormActivity.class);
            screenLauncher.launch(intent);
        });
        findViewById(R.id.btnAdminUserFilters).setOnClickListener(v -> {
            LinearLayout panel = findViewById(R.id.layoutAdminUserFilters);
            panel.setVisibility(panel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
        findViewById(R.id.btnAdminUserApplyFilters).setOnClickListener(v -> loadUsers(false));
        findViewById(R.id.btnAdminUsersNext).setOnClickListener(v -> loadUsers(true));
        findViewById(R.id.btnAdminSearch).setOnClickListener(v -> loadUsers(false));
        searchView.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                loadUsers(false);
                return true;
            }
            return false;
        });
        loadDepartmentFilterOptions();
        loadUsers(false);
    }

    private void bindFilterDropdowns() {
        List<String> roleLabels = AdminUserRoles.filterLabels();
        roleValues.put(roleLabels.get(0), "");
        for (String label : AdminUserRoles.labels()) {
            roleValues.put(label, AdminUserRoles.backendValue(label));
        }
        setDropdown(roleView, roleLabels, roleValues, label -> {
            String value = roleValues.get(label);
            roleFilter = value == null || value.isEmpty() ? null : value;
        }, "All roles");

        Map<String, String> statusValues = new LinkedHashMap<>();
        statusValues.put("Any status", "");
        statusValues.put("Active", "true");
        statusValues.put("Inactive", "false");
        setDropdown(statusView, new ArrayList<>(statusValues.keySet()), statusValues, label -> {
            String value = statusValues.get(label);
            activeFilter = value == null || value.isEmpty() ? null : value;
        }, "Any status");
        setDropdown(departmentView, new ArrayList<>(), departmentIds, label -> {
            String value = departmentIds.get(label);
            departmentFilter = value == null || value.isEmpty() ? null : value;
            programFilter = null;
            programView.setText("All programs", false);
            loadProgramFilterOptions(departmentFilter);
        }, "Loading departments...");
        setDropdown(programView, new ArrayList<>(), programIds, label -> {
            String value = programIds.get(label);
            programFilter = value == null || value.isEmpty() ? null : value;
        }, "Select department first");
    }

    private interface Selection {
        void onSelected(String label);
    }

    private void setDropdown(AutoCompleteTextView view, List<String> labels,
                             Map<String, String> values, Selection selection, String initial) {
        view.setThreshold(1);
        view.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        view.setText(initial, false);
        view.setOnItemClickListener((parent, itemView, position, id) ->
                selection.onSelected(String.valueOf(parent.getItemAtPosition(position))));
    }

    private void loadDepartmentFilterOptions() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        RetrofitClient.getApiService(this).getDepartments("Bearer " + access)
                .enqueue(new Callback<List<AcademicModels.Department>>() {
                    @Override
                    public void onResponse(Call<List<AcademicModels.Department>> call,
                                           Response<List<AcademicModels.Department>> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            showError("Could not load department filters.");
                            departmentView.setText("Departments unavailable", false);
                            return;
                        }
                        departmentIds.clear();
                        List<String> labels = new ArrayList<>();
                        labels.add("All departments");
                        departmentIds.put(labels.get(0), "");
                        for (AcademicModels.Department department : response.body()) {
                            String label = department.name;
                            labels.add(label);
                            departmentIds.put(label, String.valueOf(department.id));
                        }
                        if (response.body().isEmpty()) {
                            departmentView.setText("No departments available", false);
                        } else {
                            updateDropdown(departmentView, labels, "All departments");
                            loadProgramFilterOptions(null);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<AcademicModels.Department>> call, Throwable t) {
                        showError("Network error while loading departments.");
                        departmentView.setText("Departments unavailable", false);
                    }
                });
    }

    private void loadProgramFilterOptions(String departmentId) {
        String access = tokenManager.getAccessToken();
        if (access == null) return;
        if (filterProgramCall != null) filterProgramCall.cancel();
        programView.setEnabled(false);
        programView.setText("Loading programs...", false);
        filterProgramCall = RetrofitClient.getApiService(this)
                .getPrograms("Bearer " + access, departmentId);
        filterProgramCall.enqueue(new Callback<List<AcademicModels.Program>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Program>> call,
                                   Response<List<AcademicModels.Program>> response) {
                if (call.isCanceled()) return;
                programView.setEnabled(true);
                if (!response.isSuccessful() || response.body() == null) {
                    programView.setText("Programs unavailable", false);
                    showError("Could not load program filters.");
                    return;
                }
                programIds.clear();
                List<String> labels = new ArrayList<>();
                labels.add("All programs");
                programIds.put(labels.get(0), "");
                for (AcademicModels.Program program : response.body()) {
                    String label = program.name + " (" + program.departmentName + ")";
                    labels.add(label);
                    programIds.put(label, String.valueOf(program.id));
                }
                updateDropdown(programView, labels,
                        response.body().isEmpty() ? "No programs available" : "All programs");
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Program>> call, Throwable t) {
                if (call.isCanceled()) return;
                programView.setEnabled(true);
                programView.setText("Programs unavailable", false);
                showError("Network error while loading programs.");
            }
        });
    }

    private void updateDropdown(AutoCompleteTextView view, List<String> labels, String selected) {
        view.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        view.setText(selected, false);
    }

    private void openUser(User user) {
        Intent intent = new Intent(this, AdminUserDetailActivity.class);
        intent.putExtra("user_id", user.getId());
        screenLauncher.launch(intent);
    }

    private void loadUsers(boolean nextPage) {
        if (loading) return;
        if (nextPage) {
            if (users.size() >= totalCount) return;
            page++;
        } else {
            page = 1;
            users.clear();
            adapter.notifyDataSetChanged();
            empty.setVisibility(View.GONE);
            findViewById(R.id.btnAdminUsersNext).setVisibility(View.GONE);
            pageLabel.setText("Loading users...");
        }
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        loading = true;
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        findViewById(R.id.btnAdminUsersNext).setEnabled(false);
        String search = searchView.getText() == null ? "" : searchView.getText().toString().trim();
        listCall = RetrofitClient.getApiService(this).getAdminUsers(
                "Bearer " + access, search, roleFilter, departmentFilter,
                programFilter, activeFilter, page, PAGE_SIZE);
        listCall.enqueue(new Callback<AdminModels.UserPage>() {
            @Override
            public void onResponse(Call<AdminModels.UserPage> call,
                                   Response<AdminModels.UserPage> response) {
                loading = false;
                progress.setVisibility(View.GONE);
                findViewById(R.id.btnAdminUsersNext).setEnabled(true);
                if (isFinishing()) return;
                if (response.code() == 401) {
                    AuthHelper.logout(UserManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    if (nextPage) page--;
                    showError(apiError(response));
                    return;
                }
                AdminModels.UserPage result = response.body();
                totalCount = result.count;
                page = result.page;
                if (result.results != null) users.addAll(result.results);
                adapter.notifyDataSetChanged();
                empty.setVisibility(users.isEmpty() ? View.VISIBLE : View.GONE);
                findViewById(R.id.btnAdminUsersNext).setVisibility(
                        users.size() < totalCount ? View.VISIBLE : View.GONE);
                pageLabel.setText("Page " + page + " | " + users.size() + " of " + totalCount + " users");
            }

            @Override
            public void onFailure(Call<AdminModels.UserPage> call, Throwable t) {
                loading = false;
                progress.setVisibility(View.GONE);
                findViewById(R.id.btnAdminUsersNext).setEnabled(true);
                if (isFinishing() || call.isCanceled()) return;
                if (nextPage) page--;
                showError("Network error while loading users. Check the server connection.");
            }
        });
    }

    private String apiError(Response<?> response) {
        if (response.errorBody() == null) return "Unable to load users (HTTP " + response.code() + ").";
        try {
            org.json.JSONObject body = new org.json.JSONObject(response.errorBody().string());
            java.util.Iterator<String> keys = body.keys();
            if (!keys.hasNext()) return "Unable to load users (HTTP " + response.code() + ").";
            String key = keys.next();
            return key + ": " + body.opt(key);
        } catch (java.io.IOException | org.json.JSONException ex) {
            return "Unable to load users (HTTP " + response.code() + ").";
        }
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) listCall.cancel();
        if (filterProgramCall != null) filterProgramCall.cancel();
        super.onDestroy();
    }
}
