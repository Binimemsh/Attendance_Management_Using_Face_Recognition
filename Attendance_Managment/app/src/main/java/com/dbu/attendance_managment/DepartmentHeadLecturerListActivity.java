package com.dbu.attendance_managment;

import android.content.Intent;
import java.util.Map;
import retrofit2.Call;

public class DepartmentHeadLecturerListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Lecturers"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadLecturersPage(token, page, pageSize, search);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadLecturerFormActivity.class; }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        Intent intent = new Intent(this, DepartmentHeadLecturerFormActivity.class);
        Object value = record.get("id");
        intent.putExtra("record_id", value instanceof Number ? ((Number)value).intValue() : 0);
        startActivity(intent);
    }
}
