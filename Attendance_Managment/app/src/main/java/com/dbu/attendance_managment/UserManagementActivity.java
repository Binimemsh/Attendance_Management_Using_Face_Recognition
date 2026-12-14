package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Button;
import android.widget.LinearLayout;
import android.app.AlertDialog;
import java.util.HashMap;
import java.util.Map;
import androidx.appcompat.app.AppCompatActivity;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AdminModels;
import com.dbu.attendance_managment.models.User;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UserManagementActivity extends AppCompatActivity {
    private TokenManager tokenManager;
    private Call<AdminModels.UserPage> call;
    private ProgressBar progress;
    private TextView output;
    private String roleFilter;
    private String activeFilter;
    private boolean submitting;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_admin_list);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAdminList);
        output = findViewById(R.id.tvAdminList);
        ((TextView) findViewById(R.id.tvAdminListTitle)).setText("User Management");
        LinearLayout root = (LinearLayout) findViewById(R.id.tvAdminList).getParent().getParent();
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button create = new Button(this); create.setText("Create");
        Button edit = new Button(this); edit.setText("Edit");
        Button state = new Button(this); state.setText("Activate/Deactivate");
        Button filter = new Button(this); filter.setText("Filter");
        create.setOnClickListener(v -> showCreateDialog());
        edit.setOnClickListener(v -> showEditDialog());
        state.setOnClickListener(v -> showStateDialog());
        filter.setOnClickListener(v -> showFilterDialog());
        actions.addView(create); actions.addView(edit); actions.addView(state); actions.addView(filter);
        root.addView(actions, 2);
        findViewById(R.id.btnAdminSearch).setOnClickListener(v ->
                load(((EditText) findViewById(R.id.etAdminSearch)).getText().toString().trim()));
        load("");
    }

    private LinearLayout formLayout(EditText... fields) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 16, 48, 16);
        for (EditText field : fields) layout.addView(field);
        return layout;
    }

    private EditText field(String hint, String text) {
        EditText f = new EditText(this);
        f.setHint(hint);
        f.setText(text);
        return f;
    }

    private void showCreateDialog() {
        EditText id = field("DBU University ID", "");
        EditText role = field("Role (STUDENT/LECTURER/DEPARTMENT_HEAD/ADMIN)", "STUDENT");
        EditText first = field("First name", "");
        EditText last = field("Last name", "");
        EditText email = field("Email", "");
        EditText dept = field("Department ID (required for Department Head)", "");
        EditText program = field("Program ID (optional student)", "");
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Create Account");
        b.setView(formLayout(id, role, first, last, email, dept, program));
        b.setNegativeButton("Cancel", null);
        b.setPositiveButton("Create", (d, w) -> {
            String sid = id.getText().toString().trim().toUpperCase();
            String srole = role.getText().toString().trim().toUpperCase();
            if (!sid.matches("^DBU[A-Za-z0-9_-]{4,20}$")) {
                Toast.makeText(this, "Invalid DBU University ID", Toast.LENGTH_LONG).show(); return;
            }
            if (!srole.matches("STUDENT|LECTURER|DEPARTMENT_HEAD|ADMIN")) {
                Toast.makeText(this, "Invalid role", Toast.LENGTH_LONG).show(); return;
            }
            Map<String, Object> body = new HashMap<>();
            body.put("university_id", sid);
            body.put("role", srole);
            body.put("first_name", first.getText().toString().trim());
            body.put("last_name", last.getText().toString().trim());
            body.put("email", email.getText().toString().trim());
            if (!dept.getText().toString().trim().isEmpty())
                body.put("department_id", Integer.parseInt(dept.getText().toString().trim()));
            if (!program.getText().toString().trim().isEmpty())
                body.put("program_id", Integer.parseInt(program.getText().toString().trim()));
            provision(body);
        });
        b.show();
    }

    private void provision(Map<String, Object> body) {
        if (submitting) return;
        submitting = true;
        progress.setVisibility(View.VISIBLE);
        String access = tokenManager.getAccessToken();
        RetrofitClient.getApiService(this).provisionAdminUser("Bearer " + access, body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override public void onResponse(Call<Map<String, Object>> c, Response<Map<String, Object>> r) {
                        submitting = false;
                        progress.setVisibility(View.GONE);
                        if (!r.isSuccessful()) {
                            Toast.makeText(UserManagementActivity.this,
                                    "Create failed: " + r.message(), Toast.LENGTH_LONG).show(); return;
                        }
                        Toast.makeText(UserManagementActivity.this, "Account created", Toast.LENGTH_LONG).show();
                        load("");
                    }
                    @Override public void onFailure(Call<Map<String, Object>> c, Throwable t) {
                        submitting = false;
                        progress.setVisibility(View.GONE);
                        Toast.makeText(UserManagementActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showEditDialog() {
        EditText id = field("User ID", "");
        EditText first = field("First name", "");
        EditText last = field("Last name", "");
        EditText email = field("Email", "");
        EditText dept = field("Department ID", "");
        EditText program = field("Program ID", "");
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Edit Account");
        b.setView(formLayout(id, first, last, email, dept, program));
        b.setNegativeButton("Cancel", null);
        b.setPositiveButton("Save", (d, w) -> {
            try {
                int uid = Integer.parseInt(id.getText().toString().trim());
                Map<String, Object> body = new HashMap<>();
                body.put("first_name", first.getText().toString().trim());
                body.put("last_name", last.getText().toString().trim());
                body.put("email", email.getText().toString().trim());
                if (!dept.getText().toString().trim().isEmpty())
                    body.put("department_id", Integer.parseInt(dept.getText().toString().trim()));
                if (!program.getText().toString().trim().isEmpty())
                    body.put("program_id", Integer.parseInt(program.getText().toString().trim()));
                patchUser(uid, body);
            } catch (Exception e) {
                Toast.makeText(this, "User ID and IDs must be numeric", Toast.LENGTH_LONG).show();
            }
        });
        b.show();
    }

    private void patchUser(int uid, Map<String, Object> body) {
        progress.setVisibility(View.VISIBLE);
        String access = tokenManager.getAccessToken();
        RetrofitClient.getApiService(this).patchAdminUser("Bearer " + access, uid, body)
                .enqueue(new Callback<User>() {
                    @Override public void onResponse(Call<User> c, Response<User> r) {
                        progress.setVisibility(View.GONE);
                        if (!r.isSuccessful()) {
                            Toast.makeText(UserManagementActivity.this, "Update failed: " + r.message(), Toast.LENGTH_LONG).show(); return;
                        }
                        Toast.makeText(UserManagementActivity.this, "Account updated", Toast.LENGTH_LONG).show();
                        load("");
                    }
                    @Override public void onFailure(Call<User> c, Throwable t) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(UserManagementActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showStateDialog() {
        EditText id = field("User ID", "");
        String[] options = {"Activate", "Deactivate", "Reset password"};
        new AlertDialog.Builder(this).setTitle("Sensitive Account Action")
                .setView(formLayout(id))
                .setItems(options, (dialog, which) -> {
                    try {
                        int uid = Integer.parseInt(id.getText().toString().trim());
                        if (which == 0) setActive(uid, true);
                        else if (which == 1) setActive(uid, false);
                        else resetPassword(uid);
                    } catch (Exception e) {
                        Toast.makeText(this, "A numeric User ID is required", Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void setActive(int uid, boolean active) {
        String access = tokenManager.getAccessToken();
        Call<Map<String, Object>> call = active
                ? RetrofitClient.getApiService(this).activateAdminUser("Bearer " + access, uid)
                : RetrofitClient.getApiService(this).deactivateAdminUser("Bearer " + access, uid);
        call.enqueue(new Callback<Map<String, Object>>() {
            @Override public void onResponse(Call<Map<String, Object>> c, Response<Map<String, Object>> r) {
                if (!r.isSuccessful()) {
                    Toast.makeText(UserManagementActivity.this, "Action failed: " + r.message(), Toast.LENGTH_LONG).show(); return;
                }
                Toast.makeText(UserManagementActivity.this, active ? "Account activated" : "Account deactivated", Toast.LENGTH_LONG).show();
                load("");
            }
            @Override public void onFailure(Call<Map<String, Object>> c, Throwable t) {
                Toast.makeText(UserManagementActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showFilterDialog() {
        EditText role = field("Role filter (blank, STUDENT, LECTURER, DEPARTMENT_HEAD, ADMIN)",
                roleFilter == null ? "" : roleFilter);
        EditText active = field("Active filter (blank, true, false)",
                activeFilter == null ? "" : activeFilter);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Filter Users");
        b.setView(formLayout(role, active));
        b.setNegativeButton("Cancel", null);
        b.setPositiveButton("Apply", (d, w) -> {
            roleFilter = role.getText().toString().trim().toUpperCase();
            activeFilter = active.getText().toString().trim().toLowerCase();
            if (!roleFilter.isEmpty() &&
                    !roleFilter.matches("STUDENT|LECTURER|DEPARTMENT_HEAD|ADMIN")) {
                Toast.makeText(this, "Invalid role filter", Toast.LENGTH_LONG).show();
                return;
            }
            if (!activeFilter.isEmpty() && !activeFilter.matches("true|false")) {
                Toast.makeText(this, "Active filter must be true or false", Toast.LENGTH_LONG).show();
                return;
            }
            load(((EditText) findViewById(R.id.etAdminSearch)).getText().toString().trim());
        });
        b.show();
    }

    private void resetPassword(int uid) {
        new AlertDialog.Builder(this).setTitle("Reset password")
                .setMessage("Generate a temporary password and require the user to change it?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (d, w) -> {
                    String access = tokenManager.getAccessToken();
                    RetrofitClient.getApiService(this).resetAdminUserPassword("Bearer " + access, uid)
                            .enqueue(new Callback<Map<String, Object>>() {
                                @Override public void onResponse(Call<Map<String, Object>> c, Response<Map<String, Object>> r) {
                                    if (!r.isSuccessful()) {
                                        Toast.makeText(UserManagementActivity.this, "Reset failed: " + r.message(), Toast.LENGTH_LONG).show(); return;
                                    }
                                    Object password = r.body() == null ? null : r.body().get("temporary_password");
                                    Toast.makeText(UserManagementActivity.this,
                                            password == null ? "Password reset" : "Temporary password: " + password,
                                            Toast.LENGTH_LONG).show();
                                }
                                @Override public void onFailure(Call<Map<String, Object>> c, Throwable t) {
                                    Toast.makeText(UserManagementActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                                }
                            });
                }).show();
    }

    private void load(String search) {
        progress.setVisibility(View.VISIBLE);
        String access = tokenManager.getAccessToken();
        if (access == null) { AuthHelper.logout(this, tokenManager); return; }
        call = RetrofitClient.getApiService(this).getAdminUsers(
                "Bearer " + access,
                search,
                roleFilter,
                null,
                null,
                activeFilter);
        call.enqueue(new Callback<AdminModels.UserPage>() {
            @Override public void onResponse(Call<AdminModels.UserPage> c, Response<AdminModels.UserPage> r) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (r.code() == 401) { AuthHelper.logout(UserManagementActivity.this, tokenManager); return; }
                if (!r.isSuccessful() || r.body() == null) {
                    output.setText("Unable to load users."); return;
                }
                if (r.body().results == null || r.body().results.isEmpty()) {
                    output.setText("No users found."); return;
                }
                StringBuilder b = new StringBuilder();
                for (User u : r.body().results) {
                    b.append("ID ").append(u.getId()).append(" | ")
                            .append(u.getUniversityId()).append(" — ").append(u.getFullName())
                            .append(" (").append(u.getRole()).append(", ")
                            .append(u.isActive() ? "Active" : "Inactive").append(")\n");
                }
                output.setText(b.toString().trim());
            }
            @Override public void onFailure(Call<AdminModels.UserPage> c, Throwable t) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                output.setText("Network error: " + t.getMessage());
            }
        });
    }

    @Override protected void onDestroy() {
        if (call != null) call.cancel();
        super.onDestroy();
    }
}
