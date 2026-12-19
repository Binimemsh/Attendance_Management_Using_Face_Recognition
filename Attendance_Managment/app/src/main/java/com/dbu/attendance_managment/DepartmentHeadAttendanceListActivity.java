package com.dbu.attendance_managment;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadAttendanceListActivity extends AppCompatActivity {
    private final List<Map<String, Object>> rows = new ArrayList<>();
    private final Map<String, String> filters = new HashMap<>();
    private final Map<String, Map<String, String>> choices = new HashMap<>();
    private ApiService api;
    private String token;
    private int page = 1;
    private int totalCount;
    private DepartmentHeadRowAdapter adapter;
    private ProgressBar progress;
    private TextView error;
    private TextView empty;
    private TextInputEditText startDate;
    private TextInputEditText endDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_attendance);
        api = RetrofitClient.getApiService(this);
        token = "Bearer " + new TokenManager(this).getAccessToken();
        progress = findViewById(R.id.pbAttendanceList);
        error = findViewById(R.id.tvAttendanceError);
        empty = findViewById(R.id.tvAttendanceEmpty);
        startDate = findViewById(R.id.etAttendanceStart);
        endDate = findViewById(R.id.etAttendanceEnd);
        RecyclerView list = findViewById(R.id.rvAttendanceSessions);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DepartmentHeadRowAdapter(rows, this::openSession);
        list.setAdapter(adapter);
        startDate.setOnClickListener(v -> chooseDate(startDate));
        endDate.setOnClickListener(v -> chooseDate(endDate));
        findViewById(R.id.btnAttendanceBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAttendanceApply).setOnClickListener(v -> applyFilters());
        findViewById(R.id.btnAttendanceClear).setOnClickListener(v -> clearFilters());
        findViewById(R.id.btnAttendanceNext).setOnClickListener(v -> {
            page++;
            loadSessions();
        });
        setOptions(
                (AutoCompleteTextView) findViewById(R.id.actAttendanceStatus),
                "status", new String[]{"All statuses", "Present", "Absent", "Late", "Excused"},
                new String[]{"", "PRESENT", "ABSENT", "LATE", "EXCUSED"}
        );
        loadOptions();
        loadSessions();
    }

    private void loadOptions() {
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Could not load filter options. Retry after checking your connection.");
                    return;
                }
                bindOptions("program", R.id.actAttendanceProgram, response.body().get("programs"),
                        item -> item.get("code") + " — " + item.get("name"));
                bindOptions("course", R.id.actAttendanceCourse, response.body().get("courses"),
                        item -> item.get("code") + " — " + item.get("title"));
                bindOptions("lecturer", R.id.actAttendanceLecturer, response.body().get("lecturers"),
                        item -> String.valueOf(item.get("name")));
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                showError("Network error while loading filter options.");
            }
        });
    }

    private interface LabelMaker {
        String label(Map<String, Object> item);
    }

    private void bindOptions(String key, int viewId, Object raw, LabelMaker labelMaker) {
        Map<String, String> ids = new LinkedHashMap<>();
        List<String> labels = new ArrayList<>();
        labels.add("All " + key + "s");
        ids.put(labels.get(0), "");
        if (raw instanceof List) {
            for (Object value : (List<?>) raw) {
                if (!(value instanceof Map)) continue;
                Map<String, Object> item = (Map<String, Object>) value;
                String label = labelMaker.label(item);
                labels.add(label);
                ids.put(label, String.valueOf(item.get("id")));
            }
        }
        choices.put(key, ids);
        setDropdown((AutoCompleteTextView) findViewById(viewId), key, labels);
    }

    private void setOptions(AutoCompleteTextView view, String key, String[] labels, String[] values) {
        List<String> items = new ArrayList<>();
        Map<String, String> ids = new LinkedHashMap<>();
        for (int i = 0; i < labels.length; i++) {
            items.add(labels[i]);
            ids.put(labels[i], values[i]);
        }
        choices.put(key, ids);
        setDropdown(view, key, items);
    }

    private void setDropdown(AutoCompleteTextView view, String key, List<String> labels) {
        view.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        view.setOnItemClickListener((parent, itemView, position, id) -> {
            String label = String.valueOf(parent.getItemAtPosition(position));
            filters.put(key, choices.get(key).get(label));
        });
        if (!labels.isEmpty()) {
            view.setText(labels.get(0), false);
            filters.put(key, choices.get(key).get(labels.get(0)));
        }
    }

    private void chooseDate(TextInputEditText target) {
        java.util.Calendar today = java.util.Calendar.getInstance();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            String date = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                    year, month + 1, day);
            target.setText(date);
        }, today.get(java.util.Calendar.YEAR), today.get(java.util.Calendar.MONTH),
                today.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void applyFilters() {
        String start = value(startDate);
        String end = value(endDate);
        if (!start.isEmpty() && !end.isEmpty() && start.compareTo(end) > 0) {
            Toast.makeText(this, "Start date must not be after end date.", Toast.LENGTH_SHORT).show();
            return;
        }
        page = 1;
        rows.clear();
        loadSessions();
    }

    private void clearFilters() {
        startDate.setText("");
        endDate.setText("");
        for (int id : new int[]{R.id.actAttendanceProgram, R.id.actAttendanceCourse,
                R.id.actAttendanceLecturer, R.id.actAttendanceStatus}) {
            AutoCompleteTextView view = findViewById(id);
            if (view.getAdapter() != null && view.getAdapter().getCount() > 0) {
                view.setText(view.getAdapter().getItem(0).toString(), false);
                String key = id == R.id.actAttendanceProgram ? "program"
                        : id == R.id.actAttendanceCourse ? "course"
                        : id == R.id.actAttendanceLecturer ? "lecturer" : "status";
                filters.put(key, choices.get(key).get(view.getText().toString()));
            }
        }
        page = 1;
        rows.clear();
        loadSessions();
    }

    private void loadSessions() {
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        api.getDepartmentHeadAttendanceSessions(token, page, 20,
                filters.getOrDefault("course", ""),
                filters.getOrDefault("lecturer", ""),
                value(startDate), value(endDate),
                filters.getOrDefault("program", ""),
                filters.getOrDefault("status", ""))
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            showError("Unable to load attendance sessions.");
                            return;
                        }
                        Object raw = response.body().get("results");
                        if (raw instanceof List) {
                            rows.addAll((List<Map<String, Object>>) raw);
                        }
                        Object count = response.body().get("count");
                        totalCount = count instanceof Number ? ((Number) count).intValue() : rows.size();
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                        findViewById(R.id.btnAttendanceNext).setVisibility(
                                rows.size() < totalCount ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        showError("Network error. Check your server connection.");
                    }
                });
    }

    private String value(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    private void openSession(Map<String, Object> record) {
        Object value = record.get("session_id");
        int sessionId = value instanceof Number ? ((Number) value).intValue() : 0;
        if (sessionId <= 0) return;
        Intent intent = new Intent(this, DepartmentHeadAttendanceDetailActivity.class);
        intent.putExtra("session_id", sessionId);
        startActivity(intent);
    }
}
