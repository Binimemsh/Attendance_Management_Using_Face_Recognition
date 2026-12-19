package com.dbu.attendance_managment;

import android.content.Intent;
import java.util.Map;
import retrofit2.Call;
import android.os.Bundle;
import android.view.View;

public class DepartmentHeadScheduleListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Class schedules"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadSchedulesPage(token, page, pageSize, search);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadScheduleFormActivity.class; }
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        findViewById(R.id.btnDepartmentListTimetable).setVisibility(View.VISIBLE);
        findViewById(R.id.btnDepartmentListTimetable).setOnClickListener(v ->
                startActivity(new Intent(this, DepartmentHeadTimetableActivity.class)));
    }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        Intent intent = new Intent(this, DepartmentHeadScheduleFormActivity.class);
        Object value = record.get("id");
        intent.putExtra("record_id", value instanceof Number ? ((Number)value).intValue() : 0);
        startActivity(intent);
    }
}
