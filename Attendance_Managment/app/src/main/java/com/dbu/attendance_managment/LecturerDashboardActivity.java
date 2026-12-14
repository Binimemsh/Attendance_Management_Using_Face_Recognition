package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.Course;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LecturerDashboardActivity extends AppCompatActivity {
    private RecyclerView recyclerView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lecturer_dashboard);

        TokenManager tokenManager = new TokenManager(this);
        String token = "Bearer " + tokenManager.getAccessToken();

        recyclerView = findViewById(R.id.recyclerViewCourses);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnLogoutLecturer).setOnClickListener(v -> {
            AuthHelper.logout(this, tokenManager);
        });

        ApiService apiService = RetrofitClient.getApiService();
        apiService.getLecturerCourses(token).enqueue(new Callback<List<Course>>() {
            @Override
            public void onResponse(Call<List<Course>> call, Response<List<Course>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    CourseAdapter adapter = new CourseAdapter(response.body(), course -> {
                        Intent intent = new Intent(LecturerDashboardActivity.this, AttendanceSessionActivity.class);
                        intent.putExtra("COURSE_CODE", course.getCode());
                        intent.putExtra("COURSE_ID", course.getId());
                        startActivity(intent);
                    });
                    recyclerView.setAdapter(adapter);
                } else {
                    Toast.makeText(LecturerDashboardActivity.this, "Failed to load courses.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Course>> call, Throwable t) {
                Toast.makeText(LecturerDashboardActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
