package com.dbu.attendance_managment;

import android.app.DatePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.AuthHelper;
import com.dbu.attendance_managment.auth.TokenManager;
import com.dbu.attendance_managment.models.AcademicModels;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminSemesterManagementActivity extends AppCompatActivity {
    private static final String[] TERM_SUGGESTIONS = {
            "Semester 1", "Semester 2", "Summer Semester"
    };
    private static final String[] STATUS_OPTIONS = {"Upcoming", "Active", "Completed"};
    private static final String[] CURRENT_OPTIONS = {"No", "Yes"};

    private final List<AcademicModels.Semester> semesters = new ArrayList<>();
    private TokenManager tokenManager;
    private Call<List<AcademicModels.Semester>> listCall;
    private Call<Map<String, Object>> saveCall;
    private ProgressBar progress;
    private LinearLayout semesterList;
    private TextView emptyState;
    private TextView currentName;
    private TextView currentDetails;
    private TextView listHeading;
    private EditText searchInput;
    private String loadError;
    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_semester_management);

        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressSemesters);
        semesterList = findViewById(R.id.llSemesterList);
        emptyState = findViewById(R.id.tvSemesterEmptyState);
        currentName = findViewById(R.id.tvCurrentSemesterName);
        currentDetails = findViewById(R.id.tvCurrentSemesterDetails);
        listHeading = findViewById(R.id.tvSemesterListHeading);
        searchInput = findViewById(R.id.etSemesterSearch);

        MaterialToolbar toolbar = findViewById(R.id.toolbarSemesterManagement);
        toolbar.setNavigationOnClickListener(view -> finish());
        findViewById(R.id.btnCreateSemester).setOnClickListener(view -> showSemesterForm(null));
        findViewById(R.id.btnRefreshSemesters).setOnClickListener(view -> loadSemesters());
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {
                renderSemesters();
            }

            @Override
            public void afterTextChanged(Editable value) {}
        });

        loadSemesters();
    }

    private void loadSemesters() {
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        if (listCall != null) {
            listCall.cancel();
        }

        loadError = null;
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        listCall = RetrofitClient.getApiService(this)
                .getSemesters("Bearer " + accessToken);
        listCall.enqueue(new Callback<List<AcademicModels.Semester>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Semester>> call,
                                   Response<List<AcademicModels.Semester>> response) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(AdminSemesterManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    showListError("Unable to load semesters: " + response.message());
                    return;
                }
                loadError = null;
                semesters.clear();
                semesters.addAll(response.body());
                renderSemesters();
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Semester>> call, Throwable error) {
                if (isFinishing() || call.isCanceled()) return;
                progress.setVisibility(View.GONE);
                showListError("Network error while loading semesters: " + error.getMessage());
            }
        });
    }

    private void renderSemesters() {
        updateCurrentSemester();
        semesterList.removeAllViews();
        listHeading.setText("All semesters (" + semesters.size() + ")");
        if (loadError != null) {
            emptyState.setText(loadError);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        String query = searchInput.getText() == null
                ? "" : searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        int visibleCount = 0;
        for (AcademicModels.Semester semester : semesters) {
            if (!matchesSearch(semester, query)) continue;

            View row = LayoutInflater.from(this)
                    .inflate(R.layout.item_admin_semester, semesterList, false);
            bindSemesterRow(row, semester);
            semesterList.addView(row);
            visibleCount++;
        }

        if (visibleCount == 0) {
            emptyState.setText(semesters.isEmpty()
                    ? "No semesters have been created yet. Add a semester to set up the academic calendar."
                    : "No semesters match your search.");
            emptyState.setVisibility(View.VISIBLE);
        } else {
            emptyState.setVisibility(View.GONE);
        }
    }

    private boolean matchesSearch(AcademicModels.Semester semester, String query) {
        if (query.isEmpty()) return true;
        return value(semester.name).toLowerCase(Locale.ROOT).contains(query)
                || value(semester.academicYear).toLowerCase(Locale.ROOT).contains(query)
                || value(semester.status).toLowerCase(Locale.ROOT).contains(query);
    }

    private void updateCurrentSemester() {
        for (AcademicModels.Semester semester : semesters) {
            if (semester.isCurrent) {
                currentName.setText(value(semester.name));
                currentDetails.setText(value(semester.academicYear) + "  ·  "
                        + formatDate(semester.startDate) + " – " + formatDate(semester.endDate));
                return;
            }
        }
        currentName.setText("No current semester selected");
        currentDetails.setText("Choose a semester and set it as current to show the active academic term.");
    }

    private void bindSemesterRow(View row, AcademicModels.Semester semester) {
        TextView name = row.findViewById(R.id.tvSemesterName);
        TextView year = row.findViewById(R.id.tvSemesterYear);
        TextView dates = row.findViewById(R.id.tvSemesterDates);
        TextView status = row.findViewById(R.id.tvSemesterStatus);
        TextView current = row.findViewById(R.id.tvSemesterCurrent);
        MaterialButton edit = row.findViewById(R.id.btnEditSemester);

        name.setText(value(semester.name));
        year.setText("Academic year " + value(semester.academicYear));
        dates.setText(formatDate(semester.startDate) + "  –  " + formatDate(semester.endDate));
        bindStatus(status, semester.status);
        if (semester.isCurrent) {
            current.setBackground(pillBackground(R.color.status_success_bg));
            current.setTextColor(color(R.color.status_success));
            current.setVisibility(View.VISIBLE);
        } else {
            current.setVisibility(View.GONE);
        }

        View.OnClickListener editListener = view -> showSemesterForm(semester);
        row.setOnClickListener(editListener);
        edit.setOnClickListener(editListener);
    }

    private void bindStatus(TextView statusView, String status) {
        String normalized = value(status).toUpperCase(Locale.ROOT);
        int backgroundColor;
        int textColor;
        switch (normalized) {
            case "ACTIVE":
                backgroundColor = R.color.status_success_bg;
                textColor = R.color.status_success;
                break;
            case "COMPLETED":
                backgroundColor = R.color.surface_subtle;
                textColor = R.color.ink_secondary;
                break;
            default:
                backgroundColor = R.color.brand_blue_tint;
                textColor = R.color.brand_blue;
                normalized = "UPCOMING";
                break;
        }
        statusView.setText(capitalize(normalized));
        statusView.setBackground(pillBackground(backgroundColor));
        statusView.setTextColor(color(textColor));
    }

    private void showSemesterForm(AcademicModels.Semester semester) {
        boolean creating = semester == null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));

        List<String> termOptions = new ArrayList<>(Arrays.asList(TERM_SUGGESTIONS));
        if (!creating && !termOptions.contains(semester.name)) {
            termOptions.add(semester.name);
        }
        MaterialAutoCompleteTextView nameInput = addDropdown(
                form, "Semester name", termOptions.toArray(new String[0]), true);
        TextInputLayout nameLayout = getInputLayout(nameInput);
        nameLayout.setHelperText("Choose a common term or enter a custom name.");

        TextInputEditText academicYearInput = addTextField(
                form, "Academic year", "Example: 2026/2027", InputType.TYPE_CLASS_TEXT);
        MaterialAutoCompleteTextView statusInput = addDropdown(
                form, "Status", STATUS_OPTIONS, false);
        TextInputLayout statusLayout = getInputLayout(statusInput);
        statusLayout.setHelperText("Select the term's lifecycle status.");
        MaterialAutoCompleteTextView currentInput = addDropdown(
                form, "Current semester", CURRENT_OPTIONS, false);
        TextInputLayout currentLayout = getInputLayout(currentInput);
        currentLayout.setHelperText("Only one semester can be current at a time.");

        TextInputEditText startDateInput = addDateField(form, "Start date");
        TextInputEditText endDateInput = addDateField(form, "End date");
        Map<EditText, String> isoDates = new HashMap<>();
        setDateValue(startDateInput, semester == null ? null : semester.startDate, isoDates);
        setDateValue(endDateInput, semester == null ? null : semester.endDate, isoDates);

        if (creating) {
            statusInput.setText("Upcoming", false);
            currentInput.setText("No", false);
        } else {
            nameInput.setText(value(semester.name), false);
            academicYearInput.setText(value(semester.academicYear));
            statusInput.setText(statusLabel(semester.status), false);
            currentInput.setText(semester.isCurrent ? "Yes" : "No", false);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(creating ? "Create semester" : "Edit semester")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(creating ? "Create" : "Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String name = nameInput.getText() == null
                            ? "" : nameInput.getText().toString().trim();
                    String year = academicYearInput.getText() == null
                            ? "" : academicYearInput.getText().toString().trim();
                    String statusLabel = statusInput.getText() == null
                            ? "" : statusInput.getText().toString().trim();
                    String currentLabel = currentInput.getText() == null
                            ? "" : currentInput.getText().toString().trim();
                    String startDate = isoDates.get(startDateInput);
                    String endDate = isoDates.get(endDateInput);

                    if (name.isEmpty()) {
                        nameLayout.setError("Choose or enter a semester name.");
                        return;
                    }
                    nameLayout.setError(null);
                    if (year.isEmpty()) {
                        academicYearInput.setError("Academic year is required.");
                        return;
                    }
                    academicYearInput.setError(null);
                    if (statusLabel.isEmpty()) {
                        statusLayout.setError("Choose a status.");
                        return;
                    }
                    statusLayout.setError(null);
                    if (currentLabel.isEmpty()) {
                        currentLayout.setError("Choose whether this is the current semester.");
                        return;
                    }
                    currentLayout.setError(null);
                    if (startDate == null || endDate == null) {
                        Toast.makeText(this, "Choose both semester dates.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (endDate.compareTo(startDate) <= 0) {
                        Toast.makeText(this, "End date must be after start date.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    Map<String, Object> body = new HashMap<>();
                    body.put("name", name);
                    body.put("academic_year", year);
                    body.put("start_date", startDate);
                    body.put("end_date", endDate);
                    body.put("status", statusLabel.toUpperCase(Locale.ROOT));
                    body.put("is_current", "Yes".equalsIgnoreCase(currentLabel));

                    dialog.dismiss();
                    saveSemester(creating ? 0 : semester.id, body);
                }));
        dialog.show();
    }

    private MaterialAutoCompleteTextView addDropdown(
            LinearLayout parent, String hint, String[] choices, boolean allowCustom) {
        TextInputLayout field = new TextInputLayout(this);
        field.setHint(hint);
        field.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        MaterialAutoCompleteTextView input = new MaterialAutoCompleteTextView(field.getContext());
        input.setTag(field);
        input.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, choices));
        input.setThreshold(allowCustom ? 1 : 0);
        if (!allowCustom) {
            input.setKeyListener(null);
            input.setInputType(InputType.TYPE_NULL);
        }
        field.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(field, formFieldParams());
        input.setOnClickListener(view -> input.showDropDown());
        return input;
    }

    private TextInputLayout getInputLayout(View input) {
        Object tag = input.getTag();
        if (!(tag instanceof TextInputLayout)) {
            throw new IllegalStateException("Dropdown is not inside a text input layout.");
        }
        return (TextInputLayout) tag;
    }

    private TextInputEditText addTextField(
            LinearLayout parent, String hint, String helper, int inputType) {
        TextInputLayout field = new TextInputLayout(this);
        field.setHint(hint);
        field.setHelperText(helper);
        TextInputEditText input = new TextInputEditText(field.getContext());
        input.setInputType(inputType);
        input.setSingleLine(true);
        field.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(field, formFieldParams());
        return input;
    }

    private TextInputEditText addDateField(LinearLayout parent, String hint) {
        TextInputLayout field = new TextInputLayout(this);
        field.setHint(hint);
        TextInputEditText input = new TextInputEditText(field.getContext());
        input.setFocusable(false);
        input.setClickable(true);
        field.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(field, formFieldParams());
        return input;
    }

    private LinearLayout.LayoutParams formFieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        return params;
    }

    private void setDateValue(TextInputEditText input, String isoDate,
                              Map<EditText, String> isoDates) {
        if (isoDate != null && !isoDate.trim().isEmpty()) {
            isoDates.put(input, isoDate);
            input.setText(formatDate(isoDate));
        }
        input.setOnClickListener(view -> showDatePicker(input, isoDates));
    }

    private void showDatePicker(TextInputEditText input, Map<EditText, String> isoDates) {
        Calendar calendar = Calendar.getInstance();
        String existingDate = isoDates.get(input);
        if (existingDate != null) {
            try {
                Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(existingDate);
                if (parsed != null) calendar.setTime(parsed);
            } catch (ParseException ignored) {
                calendar = Calendar.getInstance();
            }
        }
        new DatePickerDialog(this, (picker, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            String isoDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    .format(selected.getTime());
            isoDates.put(input, isoDate);
            input.setText(formatDate(isoDate));
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void saveSemester(int id, Map<String, Object> body) {
        if (submitting) return;
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }

        submitting = true;
        progress.setVisibility(View.VISIBLE);
        String authorization = "Bearer " + accessToken;
        saveCall = id == 0
                ? RetrofitClient.getApiService(this).createSemester(authorization, body)
                : RetrofitClient.getApiService(this).patchSemester(authorization, id, body);
        saveCall.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                if (isFinishing()) return;
                submitting = false;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(AdminSemesterManagementActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    showMessage("Unable to save semester: " + responseError(response));
                    return;
                }
                showMessage(id == 0 ? "Semester created." : "Semester updated.");
                loadSemesters();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                if (call.isCanceled()) return;
                submitting = false;
                progress.setVisibility(View.GONE);
                showMessage("Network error while saving semester: " + error.getMessage());
            }
        });
    }

    private String responseError(Response<?> response) {
        if (response.errorBody() == null) return response.message();
        try {
            String details = response.errorBody().string();
            return details.isEmpty() ? response.message() : details;
        } catch (IOException error) {
            return response.message() + " (" + error.getMessage() + ")";
        }
    }

    private void showListError(String message) {
        loadError = message;
        renderSemesters();
    }

    private GradientDrawable pillBackground(int colorResource) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color(colorResource));
        background.setCornerRadius(dp(24));
        return background;
    }

    private String statusLabel(String status) {
        String value = value(status).toUpperCase(Locale.ROOT);
        if ("ACTIVE".equals(value)) return "Active";
        if ("COMPLETED".equals(value)) return "Completed";
        return "Upcoming";
    }

    private String formatDate(String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) return "Date not set";
        try {
            SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            input.setLenient(false);
            Date parsed = input.parse(isoDate);
            if (parsed != null) {
                return new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(parsed);
            }
        } catch (ParseException ignored) {
            return isoDate;
        }
        return isoDate;
    }

    private String value(String text) {
        return text == null ? "" : text;
    }

    private String capitalize(String text) {
        if (text.isEmpty()) return text;
        return text.substring(0, 1) + text.substring(1).toLowerCase(Locale.ROOT);
    }

    private int color(int resource) {
        return ContextCompat.getColor(this, resource);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) listCall.cancel();
        if (saveCall != null) saveCall.cancel();
        super.onDestroy();
    }
}
