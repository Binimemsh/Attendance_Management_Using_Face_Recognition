package com.dbu.attendance_managment.auth;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.dbu.attendance_managment.MainActivity;
import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.models.AuthModels;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthHelper {

    public static void logout(Activity activity, TokenManager tokenManager) {
        String refreshToken = tokenManager.getRefreshToken();
        String accessToken = tokenManager.getAccessToken();

        if (refreshToken != null && accessToken != null) {
            ApiService apiService = RetrofitClient.getApiService();
            apiService.logout("Bearer " + accessToken, new AuthModels.LogoutRequest(refreshToken))
                    .enqueue(new Callback<AuthModels.ApiResponse>() {
                        @Override
                        public void onResponse(Call<AuthModels.ApiResponse> call, Response<AuthModels.ApiResponse> response) {
                            // Server blacklist completed
                        }

                        @Override
                        public void onFailure(Call<AuthModels.ApiResponse> call, Throwable t) {
                            // Offline or network error - local clear is still performed
                        }
                    });
        }

        tokenManager.fullLogout();
        Toast.makeText(activity, "Successfully logged out.", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(activity, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
