package com.dbu.attendance_managment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.models.AcademicModels;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class DepartmentAdapter extends RecyclerView.Adapter<DepartmentAdapter.Holder> {
    private final List<AcademicModels.Department> departments = new ArrayList<>();
    private final Consumer<AcademicModels.Department> onClick;

    DepartmentAdapter(Consumer<AcademicModels.Department> onClick) {
        this.onClick = onClick;
    }

    void submitList(List<AcademicModels.Department> values) {
        departments.clear();
        departments.addAll(values);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_department, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        AcademicModels.Department department = departments.get(position);
        holder.name.setText(department.name);
        holder.code.setText("Code: " + department.code + "  |  System ID: " + department.id);
        holder.description.setText(department.description == null
                || department.description.trim().isEmpty()
                ? "No description provided" : department.description);
        boolean active = "ACTIVE".equalsIgnoreCase(department.status);
        holder.status.setText(active ? "ACTIVE" : "INACTIVE");
        holder.status.setTextColor(holder.itemView.getResources().getColor(
                active ? R.color.tint_emerald_fg : R.color.status_error,
                holder.itemView.getContext().getTheme()));
        holder.itemView.setOnClickListener(view -> onClick.accept(department));
    }

    @Override
    public int getItemCount() {
        return departments.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView code;
        final TextView description;
        final TextView status;

        Holder(View view) {
            super(view);
            name = view.findViewById(R.id.tvDepartmentName);
            code = view.findViewById(R.id.tvDepartmentCode);
            description = view.findViewById(R.id.tvDepartmentDescription);
            status = view.findViewById(R.id.tvDepartmentStatus);
        }
    }
}
