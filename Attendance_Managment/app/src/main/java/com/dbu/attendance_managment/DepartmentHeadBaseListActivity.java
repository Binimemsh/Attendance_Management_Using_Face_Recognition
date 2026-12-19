package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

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

public abstract class DepartmentHeadBaseListActivity extends AppCompatActivity {
    protected RecyclerView recyclerView;
    protected ProgressBar progressBar;
    protected TextView errorView;
    protected TextView emptyView;
    protected TextView titleView;
    protected TextInputEditText searchView;
    protected ApiService api;
    protected String token;
    protected final List<Map<String, Object>> rows = new ArrayList<>();
    protected DepartmentHeadRowAdapter adapter;
    protected int page = 1;
    protected int totalCount = 0;

    protected abstract String getListTitle();
    protected abstract Call<Map<String, Object>> loadPageCall(int page, int pageSize, String search);
    protected abstract Class<?> getCreateActivity();
    protected abstract void onRecordSelected(Map<String, Object> record);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_list);
        titleView = findViewById(R.id.tvDepartmentListTitle);
        recyclerView = findViewById(R.id.rvDepartmentList);
        progressBar = findViewById(R.id.pbDepartmentList);
        errorView = findViewById(R.id.tvDepartmentListError);
        emptyView = findViewById(R.id.tvDepartmentListEmpty);
        searchView = findViewById(R.id.etDepartmentListSearch);
        titleView.setText(getListTitle());
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DepartmentHeadRowAdapter(rows, this::onRecordSelected);
        recyclerView.setAdapter(adapter);
        token = "Bearer " + new TokenManager(this).getAccessToken();
        api = RetrofitClient.getApiService(this);

        findViewById(R.id.btnDepartmentListBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnDepartmentListCreate).setOnClickListener(v -> {
            startActivity(new android.content.Intent(this, getCreateActivity()));
        });
        searchView.setOnEditorActionListener((v, actionId, event) -> {
            rows.clear();
            page = 1;
            loadRows();
            return true;
        });
        findViewById(R.id.btnDepartmentListNext).setOnClickListener(v -> {
            page++;
            loadRows();
        });
        loadRows();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            rows.clear();
            page = 1;
            loadRows();
        }
    }

    protected void loadRows() {
        progressBar.setVisibility(View.VISIBLE);
        errorView.setVisibility(View.GONE);
        String search = searchView.getText() == null ? "" : searchView.getText().toString().trim();
        loadPageCall(page, 20, search).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load " + getListTitle().toLowerCase());
                    return;
                }
                Object raw = response.body().get("results");
                if (raw instanceof List) {
                    rows.addAll((List<Map<String, Object>>) raw);
                    Object count = response.body().get("count");
                    totalCount = count instanceof Number ? ((Number) count).intValue() : rows.size();
                } else if (response.body().containsKey("id")) {
                    rows.add(response.body());
                }
                adapter.notifyDataSetChanged();
                emptyView.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                findViewById(R.id.btnDepartmentListNext).setVisibility(
                        rows.size() < totalCount ? View.VISIBLE : View.GONE
                );
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                showError("Network error. Check your server connection.");
            }
        });
    }

    protected void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
        emptyView.setVisibility(View.GONE);
    }
}
