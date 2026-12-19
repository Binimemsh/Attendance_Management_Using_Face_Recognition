package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.dbu.attendance_managment.admin.DashboardFormatter;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AdminModels;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuditActivity extends AppCompatActivity {
    private TokenManager tokenManager;
    private Call<List<AdminModels.AuditLog>> call;
    private ProgressBar progress;
    private TextView output;
    private LinearLayout auditRows;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_admin_list);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAdminList);
        output = findViewById(R.id.tvAdminList);
        auditRows = findViewById(R.id.llAdminAuditRows);
        ((TextView) findViewById(R.id.tvAdminListTitle)).setText("Administrative Activity");
        findViewById(R.id.btnAdminSearch).setOnClickListener(v ->
                load(((EditText) findViewById(R.id.etAdminSearch)).getText().toString().trim()));
        load("");
    }

    private void load(String search) {
        progress.setVisibility(View.VISIBLE);
        auditRows.setVisibility(View.GONE);
        output.setVisibility(View.VISIBLE);
        output.setText("Loading administrative activity...");
        String access = tokenManager.getAccessToken();
        if (access == null) { AuthHelper.logout(this, tokenManager); return; }
        call = RetrofitClient.getApiService(this).getAuditLogs("Bearer " + access, search);
        call.enqueue(new Callback<List<AdminModels.AuditLog>>() {
            @Override public void onResponse(Call<List<AdminModels.AuditLog>> c, Response<List<AdminModels.AuditLog>> r) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (r.code() == 401 || r.code() == 403) { AuthHelper.logout(AuditActivity.this, tokenManager); return; }
                if (!r.isSuccessful() || r.body() == null) {
                    output.setText("Unable to load audit activity. Try searching again.");
                    return;
                }
                if (r.body().isEmpty()) {
                    output.setText("No administrative activity found.");
                    return;
                }
                auditRows.removeAllViews();
                LayoutInflater inflater = LayoutInflater.from(AuditActivity.this);
                for (AdminModels.AuditLog log : r.body()) {
                    View row = inflater.inflate(R.layout.item_admin_audit_row, auditRows, false);
                    TextView title = row.findViewById(R.id.tvAuditTitle);
                    TextView meta = row.findViewById(R.id.tvAuditMeta);
                    String target = log.target_repr == null ? "" : log.target_repr.trim();
                    title.setText(DashboardFormatter.formatAuditAction(log.action)
                            + (target.isEmpty() ? "" : " - " + target));
                    String actor = log.actor_name == null || log.actor_name.trim().isEmpty()
                            ? "System" : log.actor_name.trim();
                    meta.setText(actor + " | "
                            + DashboardFormatter.formatAuditTimestamp(log.timestamp));
                    auditRows.addView(row);
                }
                output.setVisibility(View.GONE);
                auditRows.setVisibility(View.VISIBLE);
            }
            @Override public void onFailure(Call<List<AdminModels.AuditLog>> c, Throwable t) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                output.setText("Network error: " + t.getMessage());
            }
        });
    }

    @Override protected void onDestroy() {
        if (call != null) call.cancel();
        super.onDestroy();
    }
}
