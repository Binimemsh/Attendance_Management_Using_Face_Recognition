package com.dbu.attendance_managment;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadManagementActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private TextView tvEmpty;
    private TextView tvError;
    private ProgressBar progressBar;
    private TextInputEditText etSearch;
    private Spinner spinnerSection;
    private ApiService api;
    private String token;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_management);

        recyclerView = findViewById(R.id.departmentRecycler);
        tvEmpty = findViewById(R.id.departmentEmpty);
        tvError = findViewById(R.id.departmentError);
        progressBar = findViewById(R.id.departmentListProgress);
        etSearch = findViewById(R.id.departmentSearch);
        spinnerSection = findViewById(R.id.departmentSection);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        ArrayAdapter<String> sections = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{"Students", "Lecturers", "Courses", "Programs", "Schedules", "Attendance", "Activity"}
        );
        sections.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSection.setAdapter(sections);

        TokenManager tokenManager = new TokenManager(this);
        token = "Bearer " + tokenManager.getAccessToken();
        api = RetrofitClient.getApiService(this);

        findViewById(R.id.btnDepartmentSearch).setOnClickListener(v -> loadSelected());
        spinnerSection.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                loadSelected();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        findViewById(R.id.btnDepartmentBack).setOnClickListener(v -> finish());
        loadSelected();
    }

    private void loadSelected() {
        String section = spinnerSection.getSelectedItem() == null
                ? "Students"
                : String.valueOf(spinnerSection.getSelectedItem());
        String search = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        setLoading(true);
        switch (section) {
            case "Lecturers":
                loadPage(api.getDepartmentHeadLecturersPage(token, 1, 100, search));
                break;
            case "Courses":
                loadPage(api.getDepartmentHeadCoursesPage(token, 1, 100, search));
                break;
            case "Programs":
                loadPrograms();
                break;
            case "Schedules":
                loadList(api.getDepartmentHeadSchedules(token));
                break;
            case "Attendance":
                loadList(api.getDepartmentHeadAttendance(token));
                break;
            case "Activity":
                loadPage(api.getDepartmentHeadActivity(token, 1, 100));
                break;
            default:
                loadPage(api.getDepartmentHeadStudentsPage(token, 1, 100, search));
                break;
        }
    }

    private void loadPage(Call<Map<String, Object>> call) {
        call.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                setLoading(false);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load department data.");
                    return;
                }
                Object raw = response.body().get("results");
                List<Map<String, Object>> rows = raw instanceof List ? (List<Map<String, Object>>) raw : new ArrayList<>();
                showRows(rows);
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                setLoading(false);
                showError("Network error. Check the server connection.");
            }
        });
    }

    private void loadPrograms() {
        api.getDepartmentHeadProgramsPage(token, 1, 100).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                setLoading(false);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load programs.");
                    return;
                }
                Object raw = response.body().get("results");
                if (!(raw instanceof List) && response.body().get("results") == null) {
                    raw = response.body();
                }
                List<Map<String, Object>> rows = raw instanceof List ? (List<Map<String, Object>>) raw : new ArrayList<>();
                showRows(rows);
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                setLoading(false);
                showError("Network error. Check the server connection.");
            }
        });
    }

    private void loadList(Call<List<Map<String, Object>>> call) {
        call.enqueue(new Callback<List<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<List<Map<String, Object>>> call, Response<List<Map<String, Object>>> response) {
                setLoading(false);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load department data.");
                    return;
                }
                showRows(response.body());
            }
            @Override
            public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                setLoading(false);
                showError("Network error. Check the server connection.");
            }
        });
    }

    private void showRows(List<Map<String, Object>> rows) {
        tvError.setVisibility(View.GONE);
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        DepartmentHeadRowAdapter adapter = new DepartmentHeadRowAdapter(rows);
        recyclerView.setAdapter(adapter);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        tvError.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.GONE);
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
