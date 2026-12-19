package com.dbu.attendance_managment;

import android.content.DialogInterface;
import androidx.appcompat.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.text.InputType;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;

public class DepartmentHeadAssignmentListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Lecturer assignments"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadAssignments(token, page, pageSize);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadActivityListActivity.class; }
    @Override protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        findViewById(R.id.btnDepartmentListCreate).setVisibility(android.view.View.VISIBLE);
        findViewById(R.id.btnDepartmentListCreate).setOnClickListener(v -> showCreateDialog());
    }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        int id = record.get("id") instanceof Number ? ((Number) record.get("id")).intValue() : 0;
        new AlertDialog.Builder(this)
                .setTitle("Remove assignment?")
                .setMessage("Remove " + record.get("lecturer_name") + " from " + record.get("course_code") + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) ->
                        api.deleteDepartmentHeadAssignment(token, id).enqueue(new retrofit2.Callback<Map<String,Object>>() {
                            @Override public void onResponse(Call<Map<String,Object>> call, retrofit2.Response<Map<String,Object>> response) {
                                if (response.isSuccessful()) { rows.clear(); page = 1; loadRows(); }
                                else showError("Unable to remove assignment.");
                            }
                            @Override public void onFailure(Call<Map<String,Object>> call, Throwable t) { showError("Network error."); }
                        }))
                .show();
    }
    private void showCreateDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 24);
        EditText lecturer = field(layout, "Lecturer profile ID");
        EditText course = field(layout, "Course ID");
        EditText semester = field(layout, "Semester ID");
        EditText year = field(layout, "Academic year");
        new AlertDialog.Builder(this)
                .setTitle("Assign lecturer")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Assign", (dialog, which) -> {
                    Map<String,Object> body = new HashMap<>();
                    try {
                        body.put("lecturer", Integer.parseInt(lecturer.getText().toString().trim()));
                        body.put("course", Integer.parseInt(course.getText().toString().trim()));
                        body.put("semester", Integer.parseInt(semester.getText().toString().trim()));
                        body.put("academic_year", year.getText().toString().trim());
                    } catch (NumberFormatException e) { showError("Enter valid numeric IDs."); return; }
                    api.createDepartmentHeadAssignment(token, body).enqueue(new retrofit2.Callback<Map<String,Object>>() {
                        @Override public void onResponse(Call<Map<String,Object>> call, retrofit2.Response<Map<String,Object>> response) {
                            if (response.isSuccessful()) { rows.clear(); page = 1; loadRows(); }
                            else showError("Assignment rejected. Verify department ownership.");
                        }
                        @Override public void onFailure(Call<Map<String,Object>> call, Throwable t) { showError("Network error."); }
                    });
                })
                .show();
    }
    private EditText field(LinearLayout layout, String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        layout.addView(input);
        return input;
    }
}
