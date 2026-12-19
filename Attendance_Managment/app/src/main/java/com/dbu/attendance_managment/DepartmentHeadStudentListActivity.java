package com.dbu.attendance_managment;

import android.content.Intent;

import java.util.Map;

import retrofit2.Call;

public class DepartmentHeadStudentListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Students"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadStudentsPage(token, page, pageSize, search);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadStudentFormActivity.class; }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        Intent intent = new Intent(this, DepartmentHeadStudentFormActivity.class);
        intent.putExtra("record_id", number(record, "id"));
        intent.putExtra("view_only", false);
        startActivity(intent);
    }
    private int number(Map<String,Object> record, String key) {
        Object value = record.get(key);
        return value instanceof Number ? ((Number)value).intValue() : 0;
    }
}
