package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadProfileActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_detail);
        TextView title = findViewById(R.id.tvDepartmentDetailTitle);
        TextView content = findViewById(R.id.tvDepartmentDetailContent);
        TextView error = findViewById(R.id.tvDepartmentDetailError);
        ProgressBar progress = findViewById(R.id.pbDepartmentDetail);
        title.setText("Department profile");
        findViewById(R.id.btnDepartmentDetailBack).setOnClickListener(v -> finish());
        progress.setVisibility(View.VISIBLE);
        String token = "Bearer " + new TokenManager(this).getAccessToken();
        RetrofitClient.getApiService(this).getDepartmentHeadDepartment(token).enqueue(
                new Callback<Map<String,Object>>() {
                    @Override public void onResponse(Call<Map<String,Object>> call, Response<Map<String,Object>> response) {
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            error.setText("Unable to load department profile.");
                            error.setVisibility(View.VISIBLE);
                            return;
                        }
                        Map<String,Object> body = response.body();
                        content.setText(
                                "Name: " + body.get("name") + "\n" +
                                "Code: " + body.get("code") + "\n" +
                                "Status: " + body.get("status") + "\n\n" +
                                "Description:\n" + body.get("description")
                        );
                    }
                    @Override public void onFailure(Call<Map<String,Object>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        error.setText("Network error.");
                        error.setVisibility(View.VISIBLE);
                    }
                }
        );
    }
}
