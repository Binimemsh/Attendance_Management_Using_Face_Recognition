package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.util.Map;

import org.json.JSONException;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminUserDetailActivity extends AppCompatActivity {
    private TokenManager tokenManager;
    private TextView title;
    private TextView content;
    private TextView error;
    private ProgressBar progress;
    private int userId;
    private User user;
    private boolean busy;
    private ActivityResultLauncher<Intent> editLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_user_detail);
        tokenManager = new TokenManager(this);
        userId = getIntent().getIntExtra("user_id", 0);
        title = findViewById(R.id.tvAdminUserDetailTitle);
        content = findViewById(R.id.tvAdminUserDetailContent);
        error = findViewById(R.id.tvAdminUserDetailError);
        progress = findViewById(R.id.progressAdminUserDetail);
        editLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        setResult(RESULT_OK);
                        loadUser();
                    }
                });
        findViewById(R.id.btnAdminUserDetailBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdminUserEdit).setOnClickListener(v -> editUser());
        findViewById(R.id.btnAdminUserStatus).setOnClickListener(v -> confirmStatusChange());
        findViewById(R.id.btnAdminUserResetPassword).setOnClickListener(v -> confirmPasswordReset());
        findViewById(R.id.btnAdminUserRevokeSessions).setOnClickListener(v -> confirmSessionRevoke());
        setActionsEnabled(false);
        loadUser();
    }

    private void loadUser() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        RetrofitClient.getApiService(this).getAdminUser("Bearer " + access, userId)
                .enqueue(new Callback<User>() {
                    @Override
                    public void onResponse(Call<User> call, Response<User> response) {
                        progress.setVisibility(View.GONE);
                        if (response.code() == 401) {
                            AuthHelper.logout(AdminUserDetailActivity.this, tokenManager);
                            return;
                        }
                        if (!response.isSuccessful() || response.body() == null) {
                            showError(apiError(response));
                            return;
                        }
                        user = response.body();
                        title.setText(user.getFullName());
                        StringBuilder details = new StringBuilder();
                        details.append("Account information\n")
                                .append("Username: ").append(display(user.getUsername())).append('\n')
                                .append("DBU ID: ").append(display(user.getUniversityId())).append('\n')
                                .append("Role: ").append(AdminUserRoles.displayLabel(user.getRole())).append('\n')
                                .append("Status: ").append(user.isActive() ? "Active" : "Inactive").append('\n')
                                .append("Created: ").append(display(user.getCreatedAt())).append("\n\n")
                                .append("Personal information\n")
                                .append("Name: ").append(user.getFullName()).append('\n')
                                .append("Email: ").append(display(user.getEmail())).append('\n')
                                .append("Phone: ").append(display(user.getPhoneNumber())).append('\n')
                                .append("Department: ").append(display(user.getDepartmentName())).append('\n')
                                .append("Program: ").append(display(user.getProgramName())).append('\n')
                                .append("First login password change required: ")
                                .append(user.isMustChangePassword() ? "Yes" : "No");
                        content.setText(details.toString());
                        ((TextView) findViewById(R.id.btnAdminUserStatus))
                                .setText(user.isActive() ? "Deactivate account" : "Activate account");
                        setActionsEnabled(true);
                    }

                    @Override
                    public void onFailure(Call<User> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        if (!call.isCanceled()) showError("Network error while loading user details.");
                    }
                });
    }

    private void editUser() {
        if (user == null || busy) return;
        Intent intent = new Intent(this, AdminUserFormActivity.class);
        intent.putExtra("user_id", userId);
        editLauncher.launch(intent);
    }

    private void confirmStatusChange() {
        if (user == null || busy) return;
        boolean activate = !user.isActive();
        String action = activate ? "activate" : "deactivate";
        new MaterialAlertDialogBuilder(this)
                .setTitle((activate ? "Activate" : "Deactivate") + " account?")
                .setMessage("Are you sure you want to " + action + " "
                        + user.getFullName() + "'s account?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton(activate ? "Activate" : "Deactivate",
                        (dialog, which) -> setAccountStatus(activate))
                .show();
    }

    private void setAccountStatus(boolean activate) {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        setBusy(true);
        Call<Map<String, Object>> call = activate
                ? RetrofitClient.getApiService(this).activateAdminUser("Bearer " + access, userId)
                : RetrofitClient.getApiService(this).deactivateAdminUser("Bearer " + access, userId);
        call.enqueue(actionCallback(activate ? "Account activated." : "Account deactivated."));
    }

    private void confirmPasswordReset() {
        if (user == null || busy) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset password?")
                .setMessage("Generate a temporary password and revoke the user's existing sessions?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset password", (dialog, which) -> resetPassword())
                .show();
    }

    private void resetPassword() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        setBusy(true);
        RetrofitClient.getApiService(this).resetAdminUserPassword("Bearer " + access, userId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        setBusy(false);
                        if (response.code() == 401) {
                            AuthHelper.logout(AdminUserDetailActivity.this, tokenManager);
                            return;
                        }
                        if (!response.isSuccessful() || response.body() == null) {
                            showError(apiError(response));
                            return;
                        }
                        String temporaryPassword = String.valueOf(
                                response.body().get("temporary_password"));
                        setResult(RESULT_OK);
                        new MaterialAlertDialogBuilder(AdminUserDetailActivity.this)
                                .setTitle("Temporary password generated")
                                .setMessage("Share this password securely with the user:\n\n"
                                        + temporaryPassword
                                        + "\n\nThe user must change it at the next login.")
                                .setPositiveButton("Done", (dialog, which) -> loadUser())
                                .show();
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        setBusy(false);
                        showError("Network error. The password was not reset.");
                    }
                });
    }

    private void confirmSessionRevoke() {
        if (user == null || busy) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Revoke sessions?")
                .setMessage("This signs the user out of registered devices.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Revoke", (dialog, which) -> revokeSessions())
                .show();
    }

    private void revokeSessions() {
        String access = tokenManager.getAccessToken();
        if (access == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        setBusy(true);
        RetrofitClient.getApiService(this).revokeAdminUserSessions("Bearer " + access, userId)
                .enqueue(actionCallback("User sessions revoked."));
    }

    private Callback<Map<String, Object>> actionCallback(String successMessage) {
        return new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                setBusy(false);
                if (response.code() == 401) {
                    AuthHelper.logout(AdminUserDetailActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    showError(apiError(response));
                    return;
                }
                setResult(RESULT_OK);
                Toast.makeText(AdminUserDetailActivity.this, successMessage, Toast.LENGTH_SHORT).show();
                loadUser();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                setBusy(false);
                showError("Network error. The action was not completed.");
            }
        };
    }

    private void setBusy(boolean value) {
        busy = value;
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
        setActionsEnabled(!value && user != null);
    }

    private void setActionsEnabled(boolean enabled) {
        findViewById(R.id.btnAdminUserEdit).setEnabled(enabled);
        findViewById(R.id.btnAdminUserStatus).setEnabled(enabled);
        findViewById(R.id.btnAdminUserResetPassword).setEnabled(enabled);
        findViewById(R.id.btnAdminUserRevokeSessions).setEnabled(enabled);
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
        } catch (IOException | JSONException ex) {
            return "Request failed (HTTP " + response.code() + ").";
        }
    }

    private String display(String value) {
        return value == null || value.trim().isEmpty() ? "Not provided" : value;
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }
}
