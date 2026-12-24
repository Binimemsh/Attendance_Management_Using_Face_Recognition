package com.dbu.attendance_managment.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.dbu.attendance_managment.models.User;

public class TokenManager {
    private static final String TAG = "TokenManager";
    private static final String SECURE_PREFS = "dbu_secure_prefs";
    private static final String FALLBACK_PREFS = "dbu_fallback_prefs";

    private static final String KEY_ACCESS_TOKEN = "key_access_token";
    private static final String KEY_REFRESH_TOKEN = "key_refresh_token";
    private static final String KEY_UNIVERSITY_ID = "key_university_id";
    private static final String KEY_USER_ROLE = "key_user_role";
    private static final String KEY_USER_NAME = "key_user_name";
    private static final String KEY_USER_EMAIL = "key_user_email";
    private static final String KEY_MUST_CHANGE_PASSWORD = "key_must_change_password";
    private static final String KEY_BIOMETRIC_ENABLED = "key_biometric_enabled";

    private SharedPreferences sharedPreferences;
    private boolean secureStorageAvailable = true;

    public TokenManager(Context context) {
        try {
            MasterKey masterKey = new MasterKey.Builder(context.getApplicationContext())
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            sharedPreferences = EncryptedSharedPreferences.create(
                    context.getApplicationContext(),
                    SECURE_PREFS,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            Log.e(TAG, "EncryptedSharedPreferences initialization failed; secure session storage unavailable", e);
            secureStorageAvailable = false;
            sharedPreferences = null;
        }
    }

    public void saveSession(String accessToken, String refreshToken, User user) {
        if (!secureStorageAvailable || sharedPreferences == null) {
            Log.e(TAG, "Refusing to save authentication tokens without secure storage");
            return;
        }
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_ACCESS_TOKEN, accessToken);
        editor.putString(KEY_REFRESH_TOKEN, refreshToken);
        if (user != null) {
            editor.putString(KEY_UNIVERSITY_ID, user.getUniversityId());
            editor.putString(KEY_USER_ROLE, user.getRole());
            editor.putString(KEY_USER_NAME, user.getFullName());
            editor.putString(KEY_USER_EMAIL, user.getEmail());
            editor.putBoolean(KEY_MUST_CHANGE_PASSWORD, user.isMustChangePassword());
        }
        editor.apply();
    }

    public void updateAccessToken(String newAccessToken) {
        if (!secureStorageAvailable || sharedPreferences == null) return;
        sharedPreferences.edit().putString(KEY_ACCESS_TOKEN, newAccessToken).apply();
    }

    public String getAccessToken() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_ACCESS_TOKEN, null);
    }

    public String getRefreshToken() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_REFRESH_TOKEN, null);
    }

    public String getUniversityId() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_UNIVERSITY_ID, null);
    }

    public String getUserRole() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_USER_ROLE, null);
    }

    public String getUserName() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_USER_NAME, null);
    }

    public String getUserEmail() {
        if (!secureStorageAvailable || sharedPreferences == null) return null;
        return sharedPreferences.getString(KEY_USER_EMAIL, null);
    }

    public boolean isMustChangePassword() {
        if (!secureStorageAvailable || sharedPreferences == null) return false;
        return sharedPreferences.getBoolean(KEY_MUST_CHANGE_PASSWORD, false);
    }

    public void setMustChangePassword(boolean value) {
        if (!secureStorageAvailable || sharedPreferences == null) return;
        sharedPreferences.edit().putBoolean(KEY_MUST_CHANGE_PASSWORD, value).apply();
    }

    public boolean isBiometricEnabled() {
        if (!secureStorageAvailable || sharedPreferences == null) return false;
        return sharedPreferences.getBoolean(KEY_BIOMETRIC_ENABLED, false);
    }

    public void setBiometricEnabled(boolean enabled) {
        if (!secureStorageAvailable || sharedPreferences == null) return;
        sharedPreferences.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply();
    }

    public boolean isLoggedIn() {
        return getAccessToken() != null && getUniversityId() != null;
    }

    public void clear() {
        if (!secureStorageAvailable || sharedPreferences == null) return;
        boolean bioEnabled = isBiometricEnabled();
        String savedUniId = getUniversityId();
        sharedPreferences.edit().clear().apply();
        // Preserve biometric preference and last university ID for convenient biometric unlock if desired
        if (bioEnabled && savedUniId != null) {
            sharedPreferences.edit()
                    .putBoolean(KEY_BIOMETRIC_ENABLED, true)
                    .putString(KEY_UNIVERSITY_ID, savedUniId)
                    .apply();
        }
    }

    public void fullLogout() {
        if (!secureStorageAvailable || sharedPreferences == null) return;
        sharedPreferences.edit().clear().apply();
    }
}
