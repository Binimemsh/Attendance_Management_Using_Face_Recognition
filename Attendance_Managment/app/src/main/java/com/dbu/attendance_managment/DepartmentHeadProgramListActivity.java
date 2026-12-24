package com.dbu.attendance_managment;

import android.content.Intent;
import java.util.Map;
import retrofit2.Call;

public class DepartmentHeadProgramListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Programs"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadProgramsPage(token, page, pageSize);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadProgramFormActivity.class; }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        Intent intent = new Intent(this, DepartmentHeadProgramFormActivity.class);
        Object value = record.get("id");
        intent.putExtra("record_id", value instanceof Number ? ((Number)value).intValue() : 0);
        startActivity(intent);
    }
}
