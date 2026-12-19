package com.dbu.attendance_managment;

import java.util.Map;
import retrofit2.Call;

public class DepartmentHeadActivityListActivity extends DepartmentHeadBaseListActivity {
    @Override protected String getListTitle() { return "Department activity"; }
    @Override protected Call<Map<String,Object>> loadPageCall(int page, int pageSize, String search) {
        return api.getDepartmentHeadActivity(token, page, pageSize);
    }
    @Override protected Class<?> getCreateActivity() { return DepartmentHeadProfileActivity.class; }
    @Override protected void onRecordSelected(Map<String,Object> record) {
        // Activity entries are audit records and are read-only.
    }
    @Override protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        findViewById(R.id.btnDepartmentListCreate).setVisibility(android.view.View.GONE);
    }
}
