package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.BiometricHelper;
import com.dbu.attendance_managment.auth.PasswordValidator;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.auth.UniversityIdValidator;
import com.dbu.attendance_managment.models.AuthModels;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private TextInputEditText etUniversityId;
    private TextInputEditText etPassword;
    private MaterialButton btnLogin;
    private MaterialButton btnBiometricLogin;
    private TextView tvForgotPassword;
    private TextView tvErrorMessage;
    private TextView tvServerConfig;
    private ProgressBar progressBar;
    private TokenManager tokenManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tokenManager = new TokenManager(this);

        etUniversityId = findViewById(R.id.etUniversityId);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnBiometricLogin = findViewById(R.id.btnBiometricLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvErrorMessage = findViewById(R.id.tvErrorMessage);
        tvServerConfig = findViewById(R.id.tvServerConfig);
        progressBar = findViewById(R.id.progressBar);

        updateServerConfigText();
        tvServerConfig.setOnClickListener(v -> showServerConfigDialog());

        // Pre-fill previous University ID if available
        if (tokenManager.getUniversityId() != null) {
            etUniversityId.setText(tokenManager.getUniversityId());
        }

        setupBiometricButton();

        btnLogin.setOnClickListener(v -> performLogin());

        tvForgotPassword.setOnClickListener(v -> showPasswordResetDialog());

        // Check if user already has an active session
        if (tokenManager.isLoggedIn()) {
            if (tokenManager.isBiometricEnabled() && BiometricHelper.isBiometricAvailable(this)) {
                triggerBiometricUnlock();
            } else {
                navigateToDashboard(tokenManager.getUserRole());
            }
        }
    }

    private void updateServerConfigText() {
        if (tvServerConfig != null) {
            String url = RetrofitClient.getBaseUrl(this);
            tvServerConfig.setText("Server: " + url + " (Tap to change)");
        }
    }

    private void showServerConfigDialog() {
        final String currentUrl = RetrofitClient.getBaseUrl(this);

        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("e.g. 10.18.61.61:8000 or 192.168.137.1:8000");
        input.setText(currentUrl.replace("http://", "").replace("/", ""));
        input.setPadding(32, 24, 32, 24);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(48, 16, 48, 16);

        TextView infoText = new TextView(this);
        infoText.setText("If using a physical phone, enter your PC's IP address. Detected network options:\n- LAN/Wi-Fi: 10.18.61.61:8000\n- Hotspot: 192.168.137.1:8000\n- Emulator: 10.0.2.2:8000\n");
        infoText.setTextSize(13);
        layout.addView(infoText);
        layout.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Configure Server IP")
                .setView(layout)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newHost = input.getText().toString().trim();
                    if (!newHost.isEmpty()) {
                        RetrofitClient.setBaseUrl(MainActivity.this, newHost);
                        updateServerConfigText();
                        Toast.makeText(MainActivity.this, "Server URL updated to: " + RetrofitClient.getBaseUrl(MainActivity.this), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Use 10.18.61.61", (dialog, which) -> {
                    RetrofitClient.setBaseUrl(MainActivity.this, "http://10.18.61.61:8000/");
                    updateServerConfigText();
                    Toast.makeText(MainActivity.this, "Server URL updated to 10.18.61.61:8000", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupBiometricButton() {
        if (BiometricHelper.isBiometricAvailable(this) && tokenManager.isBiometricEnabled()) {
            btnBiometricLogin.setVisibility(View.VISIBLE);
            btnBiometricLogin.setOnClickListener(v -> triggerBiometricUnlock());
        } else {
            btnBiometricLogin.setVisibility(View.GONE);
        }
    }

    private void triggerBiometricUnlock() {
        BiometricHelper.showBiometricPrompt(
                this,
                "DBU Biometric Unlock",
                "Verify identity to access your account",
                new BiometricHelper.BiometricAuthCallback() {
                    @Override
                    public void onSuccess() {
                        Toast.makeText(MainActivity.this, "Biometric authentication successful.", Toast.LENGTH_SHORT).show();
                        navigateToDashboard(tokenManager.getUserRole());
                    }

                    @Override
                    public void onError(int errorCode, String errorMessage) {
                        showError("Biometric unlock error: " + errorMessage);
                    }

                    @Override
                    public void onFailed() {
                        showError("Biometric recognition failed. Please use your password.");
                    }
                }
        );
    }

    private void performLogin() {
        hideError();

        String universityId = etUniversityId.getText() != null ? etUniversityId.getText().toString().trim().toUpperCase() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        // Client-side validation
        String idError = UniversityIdValidator.getValidationMessage(universityId);
        if (idError != null) {
            showError(idError);
            etUniversityId.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            showError("Please enter your password.");
            etPassword.requestFocus();
            return;
        }

        setLoading(true);

        ApiService apiService = RetrofitClient.getApiService(this);
        AuthModels.LoginRequest request = new AuthModels.LoginRequest(
                universityId,
                password,
                android.os.Build.MODEL,
                "Android " + android.os.Build.VERSION.RELEASE
        );

        apiService.login(request).enqueue(new Callback<AuthModels.LoginResponse>() {
            @Override
            public void onResponse(Call<AuthModels.LoginResponse> call, Response<AuthModels.LoginResponse> response) {
                setLoading(false);

                if (response.isSuccessful() && response.body() != null) {
                    AuthModels.LoginResponse loginBody = response.body();
                    User user = loginBody.getUser();

                    tokenManager.saveSession(
                            loginBody.getAccessToken(),
                            loginBody.getRefreshToken(),
                            user
                    );

                    // Never offer or enable quick unlock before mandatory password change is complete.
                    if (!user.isMustChangePassword()
                            && BiometricHelper.isBiometricAvailable(MainActivity.this)
                            && !tokenManager.isBiometricEnabled()) {
                        offerBiometricEnrollment(user);
                    } else if (user != null && user.isMustChangePassword()) {
                        showMandatoryChangePasswordDialog(user, loginBody.getAccessToken());
                    } else {
                        navigateToDashboard(user != null ? user.getRole() : tokenManager.getUserRole());
                    }
                } else {
                    String errorMsg = "Invalid credentials. Please verify your University ID and password.";
                    try {
                        if (response.errorBody() != null) {
                            String errStr = response.errorBody().string();
                            JSONObject json = new JSONObject(errStr);
                            if (json.has("detail")) {
                                errorMsg = json.getString("detail");
                            }
                        }
                    } catch (Exception e) {
                        // ignore and use default
                    }
                    showError(errorMsg);
                }
            }

            @Override
            public void onFailure(Call<AuthModels.LoginResponse> call, Throwable t) {
                setLoading(false);
                String currentUrl = RetrofitClient.getBaseUrl(MainActivity.this);
                showError("Connection failed to " + currentUrl + ". Ensure the Django server is running. If you are using a physical phone, tap 'Server' above and enter your PC's IP (e.g. 10.18.61.61:8000).");
            }
        });
    }

    private void offerBiometricEnrollment(User user) {
        new AlertDialog.Builder(this)
                .setTitle("Enable Biometric Unlock?")
                .setMessage("Would you like to enable fingerprint or face unlock for faster access on this device?")
                .setPositiveButton("Enable", (dialog, which) -> {
                    tokenManager.setBiometricEnabled(true);
                    Toast.makeText(this, "Biometric unlock enabled.", Toast.LENGTH_SHORT).show();
                    if (user.isMustChangePassword()) {
                        showMandatoryChangePasswordDialog(user, tokenManager.getAccessToken());
                    } else {
                        navigateToDashboard(user.getRole());
                    }
                })
                .setNegativeButton("Not Now", (dialog, which) -> {
                    tokenManager.setBiometricEnabled(false);
                    if (user.isMustChangePassword()) {
                        showMandatoryChangePasswordDialog(user, tokenManager.getAccessToken());
                    } else {
                        navigateToDashboard(user.getRole());
                    }
                })
                .setCancelable(false)
                .show();
    }

    private void showMandatoryChangePasswordDialog(User user, String token) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();

        TextInputEditText etOldPass = dialogView.findViewById(R.id.etOldPassword);
        TextInputEditText etNewPass = dialogView.findViewById(R.id.etNewPassword);
        TextInputEditText etConfirmPass = dialogView.findViewById(R.id.etConfirmNewPassword);
        TextView tvError = dialogView.findViewById(R.id.tvChangePassError);
        ProgressBar pbLoading = dialogView.findViewById(R.id.pbChangePassLoading);
        Button btnSubmit = dialogView.findViewById(R.id.btnSubmitChangePassword);

        btnSubmit.setOnClickListener(v -> {
            String oldPass = etOldPass.getText() != null ? etOldPass.getText().toString().trim() : "";
            String newPass = etNewPass.getText() != null ? etNewPass.getText().toString().trim() : "";
            String confirmPass = etConfirmPass.getText() != null ? etConfirmPass.getText().toString().trim() : "";

            String passError = PasswordValidator.getValidationMessage(newPass);
            if (passError != null) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText(passError);
                return;
            }

            if (!newPass.equals(confirmPass)) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("New passwords do not match.");
                return;
            }

            tvError.setVisibility(View.GONE);
            pbLoading.setVisibility(View.VISIBLE);
            btnSubmit.setEnabled(false);

            ApiService apiService = RetrofitClient.getApiService(this);
            AuthModels.ChangePasswordRequest req = new AuthModels.ChangePasswordRequest(oldPass, newPass, confirmPass);
            apiService.changeFirstLoginPassword("Bearer " + token, req).enqueue(new Callback<AuthModels.LoginResponse>() {
                @Override
                public void onResponse(Call<AuthModels.LoginResponse> call, Response<AuthModels.LoginResponse> response) {
                    pbLoading.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    if (response.isSuccessful() && response.body() != null) {
                        AuthModels.LoginResponse session = response.body();
                        User updatedUser = session.getUser();
                        tokenManager.saveSession(
                                session.getAccessToken(),
                                session.getRefreshToken(),
                                updatedUser
                        );
                        Toast.makeText(MainActivity.this, "Password updated successfully.", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        navigateToDashboard(updatedUser != null ? updatedUser.getRole() : user.getRole());
                    } else {
                        tvError.setVisibility(View.VISIBLE);
                        tvError.setText("Failed to change password. Please verify current password.");
                    }
                }

                @Override
                public void onFailure(Call<AuthModels.LoginResponse> call, Throwable t) {
                    pbLoading.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    tvError.setVisibility(View.VISIBLE);
                    tvError.setText("Network error: " + t.getMessage());
                }
            });
        });

        dialog.show();
    }

    private void showPasswordResetDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_password_reset, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        View layoutStep1 = dialogView.findViewById(R.id.layoutStep1Request);
        View layoutStep2 = dialogView.findViewById(R.id.layoutStep2Confirm);
        TextInputEditText etUniId = dialogView.findViewById(R.id.etResetUniId);
        TextInputEditText etEmail = dialogView.findViewById(R.id.etResetEmail);
        TextInputEditText etToken = dialogView.findViewById(R.id.etResetToken);
        TextInputEditText etNewPass = dialogView.findViewById(R.id.etResetNewPassword);
        TextInputEditText etConfirmPass = dialogView.findViewById(R.id.etResetConfirmPassword);
        Button btnRequest = dialogView.findViewById(R.id.btnSubmitResetRequest);
        Button btnConfirm = dialogView.findViewById(R.id.btnSubmitResetConfirm);
        ProgressBar pbLoading = dialogView.findViewById(R.id.pbResetLoading);
        TextView tvInstructions = dialogView.findViewById(R.id.tvResetInstructions);

        btnRequest.setOnClickListener(v -> {
            String uniId = etUniId.getText() != null ? etUniId.getText().toString().trim().toUpperCase() : "";
            String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";

            if (TextUtils.isEmpty(uniId) || TextUtils.isEmpty(email)) {
                Toast.makeText(this, "Please enter both University ID and email.", Toast.LENGTH_SHORT).show();
                return;
            }

            pbLoading.setVisibility(View.VISIBLE);
            btnRequest.setEnabled(false);

            ApiService api = RetrofitClient.getApiService(this);
            api.requestPasswordReset(new AuthModels.PasswordResetRequest(uniId, email))
                    .enqueue(new Callback<AuthModels.PasswordResetResponse>() {
                        @Override
                        public void onResponse(Call<AuthModels.PasswordResetResponse> call, Response<AuthModels.PasswordResetResponse> response) {
                            pbLoading.setVisibility(View.GONE);
                            btnRequest.setEnabled(true);
                            if (response.isSuccessful() && response.body() != null) {
                                String recToken = response.body().getRecoveryToken();
                                layoutStep1.setVisibility(View.GONE);
                                layoutStep2.setVisibility(View.VISIBLE);
                                tvInstructions.setText("Enter the recovery token and specify your new strong password.");
                                if (recToken != null && !recToken.isEmpty()) {
                                    etToken.setText(recToken);
                                }
                            } else {
                                Toast.makeText(MainActivity.this, "Request submitted. If the account exists, recovery instructions will be provided.", Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<AuthModels.PasswordResetResponse> call, Throwable t) {
                            pbLoading.setVisibility(View.GONE);
                            btnRequest.setEnabled(true);
                            Toast.makeText(MainActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        btnConfirm.setOnClickListener(v -> {
            String token = etToken.getText() != null ? etToken.getText().toString().trim() : "";
            String newPass = etNewPass.getText() != null ? etNewPass.getText().toString().trim() : "";
            String confirmPass = etConfirmPass.getText() != null ? etConfirmPass.getText().toString().trim() : "";

            String passError = PasswordValidator.getValidationMessage(newPass);
            if (passError != null) {
                Toast.makeText(this, passError, Toast.LENGTH_LONG).show();
                return;
            }

            if (!newPass.equals(confirmPass)) {
                Toast.makeText(this, "Passwords do not match.", Toast.LENGTH_SHORT).show();
                return;
            }

            pbLoading.setVisibility(View.VISIBLE);
            btnConfirm.setEnabled(false);

            ApiService api = RetrofitClient.getApiService(this);
            api.confirmPasswordReset(new AuthModels.PasswordResetConfirmRequest(token, newPass, confirmPass))
                    .enqueue(new Callback<AuthModels.ApiResponse>() {
                        @Override
                        public void onResponse(Call<AuthModels.ApiResponse> call, Response<AuthModels.ApiResponse> response) {
                            pbLoading.setVisibility(View.GONE);
                            btnConfirm.setEnabled(true);
                            if (response.isSuccessful()) {
                                Toast.makeText(MainActivity.this, "Password successfully reset! Please sign in with your new password.", Toast.LENGTH_LONG).show();
                                dialog.dismiss();
                            } else {
                                Toast.makeText(MainActivity.this, "Reset failed. Please check the token.", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<AuthModels.ApiResponse> call, Throwable t) {
                            pbLoading.setVisibility(View.GONE);
                            btnConfirm.setEnabled(true);
                            Toast.makeText(MainActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        dialog.show();
    }

    private void navigateToDashboard(String role) {
        if (role == null) {
            tokenManager.clear();
            return;
        }

        Intent intent;
        switch (role) {
            case "ADMIN":
                intent = new Intent(this, AdminDashboardActivity.class);
                break;
            case "LECTURER":
                intent = new Intent(this, LecturerDashboardActivity.class);
                break;
            case "DEPARTMENT_HEAD":
                intent = new Intent(this, DepartmentHeadDashboardActivity.class);
                break;
            case "STUDENT":
                intent = new Intent(this, StudentDashboardActivity.class);
                break;
            default:
                tokenManager.clear();
                showError("Unrecognized account role: " + role + ". Please contact university administration.");
                return;
        }
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnBiometricLogin.setEnabled(!loading);
        etUniversityId.setEnabled(!loading);
        etPassword.setEnabled(!loading);
    }

    private void showError(String message) {
        tvErrorMessage.setText(message);
        tvErrorMessage.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        tvErrorMessage.setVisibility(View.GONE);
        tvErrorMessage.setText("");
    }
}
