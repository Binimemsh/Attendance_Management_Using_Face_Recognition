package com.dbu.attendance_managment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FaceEnrollmentReviewActivity extends AppCompatActivity {
    private TokenManager tokenManager;
    private LinearLayout listContainer;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_face_enrollment_review);
        tokenManager = new TokenManager(this);
        listContainer = findViewById(R.id.llFaceEnrollments);
        statusView = findViewById(R.id.tvFaceReviewStatus);
        MaterialToolbar toolbar = findViewById(R.id.faceReviewToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        loadEnrollments();
    }

    private void loadEnrollments() {
        statusView.setText("Loading pending enrollments...");
        listContainer.removeAllViews();
        String authorization = "Bearer " + tokenManager.getAccessToken();
        RetrofitClient.getApiService(this)
                .getPendingFaceEnrollments(authorization, "PENDING_VERIFICATION")
                .enqueue(new Callback<List<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<List<Map<String, Object>>> call,
                                           Response<List<Map<String, Object>>> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            statusView.setText("Unable to load face enrollments.");
                            return;
                        }
                        if (response.body().isEmpty()) {
                            statusView.setText("No face enrollments are waiting for verification.");
                            return;
                        }
                        statusView.setText(response.body().size() + " enrollment(s) waiting for verification");
                        LayoutInflater inflater = LayoutInflater.from(FaceEnrollmentReviewActivity.this);
                        for (Map<String, Object> enrollment : response.body()) {
                            View card = inflater.inflate(R.layout.item_admin_management_card,
                                    listContainer, false);
                            TextView title = card.findViewById(R.id.tvMgmtTitle);
                            TextView subtitle = card.findViewById(R.id.tvMgmtSubtitle);
                            title.setText(value(enrollment, "student_name",
                                    value(enrollment, "university_id", "Student")));
                            subtitle.setText(
                                    value(enrollment, "university_id", "") +
                                    " | " + value(enrollment, "department", "Department unavailable") +
                                    "\nSubmitted: " + value(enrollment, "submitted_at", "Unknown") +
                                    "\nImages: " + value(enrollment, "image_count", "0"));

                            int id = integerValue(enrollment, "id");
                            card.setOnClickListener(v -> showDecisionDialog(id,
                                    value(enrollment, "student_name",
                                            value(enrollment, "university_id", "Student"))));
                            listContainer.addView(card);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<Map<String, Object>>> call, Throwable throwable) {
                        statusView.setText("Network error: " + throwable.getMessage());
                    }
                });
    }

    private void showDecisionDialog(int enrollmentId, String studentName) {
        CharSequence[] choices = {"Approve", "Reject"};
        new AlertDialog.Builder(this)
                .setTitle("Review " + studentName)
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) submitDecision(enrollmentId, "VERIFIED", "");
                    else showRejectReasonDialog(enrollmentId);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRejectReasonDialog(int enrollmentId) {
        EditText reason = new EditText(this);
        reason.setHint("Reason for rejection");
        new AlertDialog.Builder(this)
                .setTitle("Reject face enrollment")
                .setView(reason)
                .setPositiveButton("Reject", (dialog, which) ->
                        submitDecision(enrollmentId, "REJECTED",
                                reason.getText().toString().trim()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void submitDecision(int enrollmentId, String decision, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("decision", decision);
        if (!reason.isEmpty()) body.put("reason", reason);

        String authorization = "Bearer " + tokenManager.getAccessToken();
        RetrofitClient.getApiService(this)
                .reviewFaceEnrollment(authorization, enrollmentId, body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!response.isSuccessful()) {
                            Toast.makeText(FaceEnrollmentReviewActivity.this,
                                    "Unable to save review (" + response.code() + ")",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        Toast.makeText(FaceEnrollmentReviewActivity.this,
                                "Face enrollment " +
                                        ("VERIFIED".equals(decision) ? "approved." : "rejected."),
                                Toast.LENGTH_SHORT).show();
                        loadEnrollments();
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        Toast.makeText(FaceEnrollmentReviewActivity.this,
                                "Network error: " + throwable.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private String value(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    private int integerValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return 0;
        }
    }
}
