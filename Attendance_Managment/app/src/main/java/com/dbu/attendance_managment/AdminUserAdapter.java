package com.dbu.attendance_managment;

import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dbu.attendance_managment.models.User;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.function.Consumer;

final class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.Holder> {
    private final List<User> users;
    private final Consumer<User> onClick;

    AdminUserAdapter(List<User> users, Consumer<User> onClick) {
        this.users = users;
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        MaterialCardView card = new MaterialCardView(parent.getContext());
        card.setRadius(14);
        card.setCardElevation(2);
        card.setUseCompatPadding(true);
        LinearLayout content = new LinearLayout(parent.getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(20, 16, 20, 16);
        TextView name = new TextView(parent.getContext());
        name.setTextSize(17);
        name.setTextColor(Color.rgb(25, 45, 70));
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView identity = new TextView(parent.getContext());
        identity.setTextSize(13);
        TextView email = new TextView(parent.getContext());
        email.setTextSize(14);
        TextView roleAndDepartment = new TextView(parent.getContext());
        roleAndDepartment.setTextSize(13);
        TextView status = new TextView(parent.getContext());
        status.setTextSize(12);
        content.addView(name);
        content.addView(identity);
        content.addView(email);
        content.addView(roleAndDepartment);
        content.addView(status);
        card.addView(content);
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = 8;
        card.setLayoutParams(params);
        return new Holder(card, name, identity, email, roleAndDepartment, status);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        User user = users.get(position);
        holder.name.setText(user.getFullName());
        holder.identity.setText("@" + user.getUsername() + "  |  " + user.getUniversityId());
        holder.email.setText(user.getEmail() == null || user.getEmail().isEmpty()
                ? "No email address" : user.getEmail());
        String department = user.getDepartmentName();
        holder.roleAndDepartment.setText(AdminUserRoles.displayLabel(user.getRole())
                + (department == null || department.isEmpty() ? "" : "  |  " + department));
        holder.status.setText(user.isActive() ? "ACTIVE" : "INACTIVE");
        holder.status.setTextColor(user.isActive() ? Color.rgb(27, 119, 74) : Color.rgb(176, 46, 46));
        holder.itemView.setOnClickListener(v -> onClick.accept(user));
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView identity;
        final TextView email;
        final TextView roleAndDepartment;
        final TextView status;

        Holder(View view, TextView name, TextView identity, TextView email,
               TextView roleAndDepartment, TextView status) {
            super(view);
            this.name = name;
            this.identity = identity;
            this.email = email;
            this.roleAndDepartment = roleAndDepartment;
            this.status = status;
        }
    }
}
