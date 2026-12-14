package com.dbu.attendance_managment.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class AuthModels {

    public static class LoginRequest {
        @SerializedName("university_id")
        private String universityId;

        @SerializedName("password")
        private String password;

        @SerializedName("device_id")
        private String deviceId;

        @SerializedName("device_name")
        private String deviceName;

        public LoginRequest(String universityId, String password) {
            this(universityId, password, "", "");
        }

        public LoginRequest(String universityId, String password, String deviceId, String deviceName) {
            this.universityId = universityId;
            this.password = password;
            this.deviceId = deviceId;
            this.deviceName = deviceName;
        }

        public String getUniversityId() { return universityId; }
        public String getPassword() { return password; }
        public String getDeviceId() { return deviceId; }
        public String getDeviceName() { return deviceName; }
    }

    public static class LoginResponse {
        @SerializedName("access")
        private String accessToken;

        @SerializedName("refresh")
        private String refreshToken;

        @SerializedName("user")
        private User user;

        public String getAccessToken() { return accessToken; }
        public String getRefreshToken() { return refreshToken; }
        public User getUser() { return user; }
    }

    public static class RefreshRequest {
        @SerializedName("refresh")
        private String refresh;

        public RefreshRequest(String refresh) {
            this.refresh = refresh;
        }

        public String getRefresh() { return refresh; }
    }

    public static class RefreshResponse {
        @SerializedName("access")
        private String access;

        public String getAccess() { return access; }
    }

    public static class LogoutRequest {
        @SerializedName("refresh")
        private String refresh;

        public LogoutRequest(String refresh) {
            this.refresh = refresh;
        }

        public String getRefresh() { return refresh; }
    }

    public static class ChangePasswordRequest {
        @SerializedName("old_password")
        private String oldPassword;

        @SerializedName("new_password")
        private String newPassword;

        @SerializedName("confirm_password")
        private String confirmPassword;

        public ChangePasswordRequest(String oldPassword, String newPassword, String confirmPassword) {
            this.oldPassword = oldPassword;
            this.newPassword = newPassword;
            this.confirmPassword = confirmPassword;
        }

        public String getOldPassword() { return oldPassword; }
        public String getNewPassword() { return newPassword; }
        public String getConfirmPassword() { return confirmPassword; }
    }

    public static class PasswordResetRequest {
        @SerializedName("university_id")
        private String universityId;

        @SerializedName("email")
        private String email;

        public PasswordResetRequest(String universityId, String email) {
            this.universityId = universityId;
            this.email = email;
        }

        public String getUniversityId() { return universityId; }
        public String getEmail() { return email; }
    }

    public static class PasswordResetResponse {
        @SerializedName("detail")
        private String detail;

        @SerializedName("recovery_token")
        private String recoveryToken;

        public String getDetail() { return detail; }
        public String getRecoveryToken() { return recoveryToken; }
    }

    public static class PasswordResetConfirmRequest {
        @SerializedName("token")
        private String token;

        @SerializedName("new_password")
        private String newPassword;

        @SerializedName("confirm_password")
        private String confirmPassword;

        public PasswordResetConfirmRequest(String token, String newPassword, String confirmPassword) {
            this.token = token;
            this.newPassword = newPassword;
            this.confirmPassword = confirmPassword;
        }

        public String getToken() { return token; }
        public String getNewPassword() { return newPassword; }
        public String getConfirmPassword() { return confirmPassword; }
    }

    public static class BiometricPolicyResponse {
        @SerializedName("biometric_allowed")
        private boolean biometricAllowed;

        @SerializedName("allowed_authenticators")
        private List<String> allowedAuthenticators;

        @SerializedName("max_session_days")
        private int maxSessionDays;

        @SerializedName("supported_types")
        private List<String> supportedTypes;

        public boolean isBiometricAllowed() { return biometricAllowed; }
        public List<String> getAllowedAuthenticators() { return allowedAuthenticators; }
        public int getMaxSessionDays() { return maxSessionDays; }
        public List<String> getSupportedTypes() { return supportedTypes; }
    }

    public static class ApiResponse {
        @SerializedName("detail")
        private String detail;

        public String getDetail() { return detail; }
    }
}
