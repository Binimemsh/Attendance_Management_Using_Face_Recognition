package com.dbu.attendance_managment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Map;

public class DepartmentHeadRowAdapter extends RecyclerView.Adapter<DepartmentHeadRowAdapter.ViewHolder> {
    private final List<Map<String, Object>> rows;
    private final java.util.function.Consumer<Map<String, Object>> onClick;

    public DepartmentHeadRowAdapter(List<Map<String, Object>> rows) {
        this(rows, null);
    }

    public DepartmentHeadRowAdapter(List<Map<String, Object>> rows,
                                    java.util.function.Consumer<Map<String, Object>> onClick) {
        this.rows = rows;
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_department_head_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> row = rows.get(position);
        String title;
        String subtitle;
        int icon = R.drawable.ic_department;
        if (row.containsKey("session_id")) {
            Object summaryValue = row.get("summary");
            Map<?, ?> summary = summaryValue instanceof Map ? (Map<?, ?>) summaryValue : java.util.Collections.emptyMap();
            Object percentage = row.get("attendance_percentage");
            title = value(row.get("course_code")) + " | " + value(row.get("course_title"));
            subtitle = "Lecturer: " + value(row.get("lecturer")) + " | " + value(row.get("date"))
                    + "\nPresent " + value(summary.get("PRESENT"))
                    + "  Absent " + value(summary.get("ABSENT"))
                    + "  Late " + value(summary.get("LATE"))
                    + "  Excused " + value(summary.get("EXCUSED"))
                    + " | " + (percentage == null ? "N/A" : percentage + "%");
            icon = R.drawable.ic_fingerprint;
        } else {
            title = first(row, "name", "student_name", "lecturer_name",
                    "title", "course_title", "description", "action");
            if (title == null) title = "Department record";
            subtitle = metadata(row);
            if (row.containsKey("university_id") || row.containsKey("student_id")) {
                icon = R.drawable.ic_groups;
            } else if (row.containsKey("course_title") || row.containsKey("course_code")) {
                icon = R.drawable.ic_course;
            } else if (row.containsKey("day_of_week") || row.containsKey("start_time")) {
                icon = R.drawable.ic_schedule;
            } else if (row.containsKey("action")) {
                icon = R.drawable.ic_history;
            }
        }

        holder.title.setText(title);
        holder.subtitle.setText(subtitle);
        holder.subtitle.setVisibility(subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        holder.icon.setImageResource(icon);
        holder.itemView.setContentDescription(subtitle.isEmpty() ? title : title + ". " + subtitle);
        holder.itemView.setClickable(onClick != null);
        holder.itemView.setFocusable(onClick != null);
        holder.itemView.setOnClickListener(onClick == null ? null : v -> onClick.accept(row));
    }

    private String value(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

    private String first(Map<String, Object> row, String... keys) {
        for (String key : keys) {
            Object value = row.get(key);
            if (value != null) return String.valueOf(value);
        }
        return null;
    }

    private String metadata(Map<String, Object> row) {
        StringBuilder text = new StringBuilder();
        for (String key : new String[]{"university_id", "student_university_id",
                "student_code", "employee_id", "code", "course_code", "course_title",
                "lecturer_university_id", "lecturer_name", "semester_label", "semester",
                "status", "department", "program", "degree_level", "academic_year",
                "due_date", "deadline", "timestamp"}) {
            Object value = row.get(key);
            if (value == null || String.valueOf(value).isEmpty()) continue;
            if (text.length() > 0) text.append(" | ");
            text.append(String.valueOf(value));
        }
        return text.toString();
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;
        final ImageView icon;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tvDepartmentRowTitle);
            subtitle = itemView.findViewById(R.id.tvDepartmentRowSubtitle);
            icon = itemView.findViewById(R.id.ivDepartmentRowIcon);
        }
    }
}
