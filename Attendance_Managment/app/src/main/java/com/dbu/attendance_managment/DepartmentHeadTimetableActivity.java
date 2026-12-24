package com.dbu.attendance_managment;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadTimetableActivity extends AppCompatActivity {
    private static final String[] DAY_LABELS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };
    private static final String[] DAY_CODES = {"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"};
    private final List<Map<String, Object>> allSchedules = new ArrayList<>();
    private final List<Map<String, Object>> visibleSchedules = new ArrayList<>();
    private ScheduleAdapter adapter;
    private ProgressBar progress;
    private TextView error;
    private TextView empty;
    private AutoCompleteTextView dayView;
    private boolean weekly;
    private boolean firstResume = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_timetable);
        progress = findViewById(R.id.pbTimetable);
        error = findViewById(R.id.tvTimetableError);
        empty = findViewById(R.id.tvTimetableEmpty);
        dayView = findViewById(R.id.actTimetableDay);
        RecyclerView list = findViewById(R.id.rvTimetable);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ScheduleAdapter();
        list.setAdapter(adapter);
        dayView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, DAY_LABELS));
        String today = new java.text.DateFormatSymbols().getWeekdays()[
                java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)];
        dayView.setText(today, false);
        dayView.setOnItemClickListener((parent, view, position, id) -> updateVisible());
        findViewById(R.id.btnTimetableBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnTimetableDaily).setOnClickListener(v -> {
            weekly = false;
            updateVisible();
        });
        findViewById(R.id.btnTimetableWeekly).setOnClickListener(v -> {
            weekly = true;
            updateVisible();
        });
        loadSchedules();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) firstResume = false;
        else loadSchedules();
    }

    private void loadSchedules() {
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        String token = "Bearer " + new TokenManager(this).getAccessToken();
        RetrofitClient.getApiService(this).getDepartmentHeadSchedules(token).enqueue(
                new Callback<List<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<List<Map<String, Object>>> call,
                                           Response<List<Map<String, Object>>> response) {
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            showError("Unable to load department schedules.");
                            return;
                        }
                        allSchedules.clear();
                        allSchedules.addAll(response.body());
                        updateVisible();
                    }

                    @Override
                    public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        showError("Network error while loading the timetable.");
                    }
                });
    }

    private void updateVisible() {
        String code = selectedDayCode();
        visibleSchedules.clear();
        for (Map<String, Object> schedule : allSchedules) {
            if (weekly || code.equals(String.valueOf(schedule.get("day_of_week")))) {
                visibleSchedules.add(schedule);
            }
        }
        visibleSchedules.sort((first, second) -> {
            int dayCompare = Integer.compare(
                    java.util.Arrays.asList(DAY_CODES).indexOf(String.valueOf(first.get("day_of_week"))),
                    java.util.Arrays.asList(DAY_CODES).indexOf(String.valueOf(second.get("day_of_week"))));
            return weekly && dayCompare != 0 ? dayCompare
                    : String.valueOf(first.get("start_time")).compareTo(String.valueOf(second.get("start_time")));
        });
        ((TextView) findViewById(R.id.tvTimetableTitle)).setText(
                weekly ? "Weekly timetable" : selectedDayLabel() + " timetable");
        adapter.notifyDataSetChanged();
        empty.setVisibility(visibleSchedules.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String selectedDayCode() {
        String label = selectedDayLabel();
        for (int i = 0; i < DAY_LABELS.length; i++) {
            if (DAY_LABELS[i].equals(label)) return DAY_CODES[i];
        }
        return "MON";
    }

    private String selectedDayLabel() {
        return dayView.getText() == null ? DAY_LABELS[0] : dayView.getText().toString();
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    private void editSchedule(Map<String, Object> schedule) {
        Object value = schedule.get("id");
        if (!(value instanceof Number)) return;
        Intent intent = new Intent(this, DepartmentHeadScheduleFormActivity.class);
        intent.putExtra("record_id", ((Number) value).intValue());
        startActivity(intent);
    }

    private final class ScheduleAdapter extends RecyclerView.Adapter<ScheduleHolder> {
        @NonNull
        @Override
        public ScheduleHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout container = new LinearLayout(parent.getContext());
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(20, 16, 20, 16);
            TextView title = new TextView(parent.getContext());
            title.setTextSize(17);
            TextView details = new TextView(parent.getContext());
            details.setTextSize(14);
            container.addView(title);
            container.addView(details);
            container.setGravity(Gravity.CENTER_VERTICAL);
            return new ScheduleHolder(container, title, details);
        }

        @Override
        public void onBindViewHolder(@NonNull ScheduleHolder holder, int position) {
            Map<String, Object> item = visibleSchedules.get(position);
            holder.title.setText(item.get("course_code") + " - " + item.get("course_title"));
            holder.details.setText(item.get("day_of_week") + " | "
                    + item.get("start_time") + " - " + item.get("end_time") + "\n"
                    + "Lecturer: " + item.get("lecturer_name") + " | Room: " + item.get("classroom_name"));
            holder.itemView.setOnClickListener(v -> editSchedule(item));
        }

        @Override
        public int getItemCount() {
            return visibleSchedules.size();
        }
    }

    private static final class ScheduleHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView details;

        ScheduleHolder(@NonNull View itemView, TextView title, TextView details) {
            super(itemView);
            this.title = title;
            this.details = details;
        }
    }
}
