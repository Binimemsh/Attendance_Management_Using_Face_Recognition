package com.dbu.attendance_managment;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.app.TimePickerDialog;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import org.json.JSONException;
import java.io.IOException;

public class DepartmentHeadGenericFormActivity extends AppCompatActivity {
    private LinearLayout fields;
    private TextView titleView;
    private TextView errorView;
    private ProgressBar progressBar;
    private ApiService api;
    private String token;
    private String formType;
    private int recordId;
    private final Map<String, EditText> inputs = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> optionIds = new LinkedHashMap<>();
    private Map<String, Object> scheduleOptions = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_form);
        fields = findViewById(R.id.departmentFormFields);
        titleView = findViewById(R.id.tvDepartmentFormTitle);
        errorView = findViewById(R.id.tvDepartmentFormError);
        progressBar = findViewById(R.id.pbDepartmentForm);
        formType = getIntent().getStringExtra("form_type");
        recordId = getIntent().getIntExtra("record_id", 0);
        if (formType == null) formType = "student";
        token = "Bearer " + new TokenManager(this).getAccessToken();
        api = RetrofitClient.getApiService(this);
        buildFields();
        titleView.setText((recordId > 0 ? "Edit " : "Create ") + formTypeLabel());

        findViewById(R.id.btnDepartmentFormCancel).setOnClickListener(v -> finish());
        findViewById(R.id.btnDepartmentFormSave).setOnClickListener(v -> save());
        if ("schedule".equals(formType)) loadScheduleOptions();
        else if ("course".equals(formType)) loadCourseOptions();
        else if (recordId > 0) loadDetail();
    }

    private String formTypeLabel() {
        switch (formType) {
            case "lecturer": return "lecturer";
            case "program": return "program";
            case "course": return "course";
            case "schedule": return "class schedule";
            default: return "student";
        }
    }

    private void buildFields() {
        if ("lecturer".equals(formType)) {
            addField("university_id", "University ID", false);
            addField("first_name", "First name", false);
            addField("last_name", "Last name", false);
            addField("email", "Email", true);
            addField("phone_number", "Phone number", false);
            addField("designation", "Designation", false);
        } else if ("program".equals(formType)) {
            addField("name", "Program name", false);
            addField("code", "Program code", false);
            addDropdownField("degree_level", "Degree level");
            addField("duration_years", "Duration in years", false);
            addDropdownField("status", "Status");
            setStaticOptions("degree_level",
                    new String[]{"Certificate", "Diploma", "Bachelor", "Master", "PhD"},
                    new String[]{"CERTIFICATE", "DIPLOMA", "BACHELOR", "MASTER", "PHD"});
            setStaticOptions("status", new String[]{"Active", "Inactive"},
                    new String[]{"ACTIVE", "INACTIVE"});
            if (recordId == 0) {
                setSelectedOption("degree_level", "BACHELOR");
                setSelectedOption("status", "ACTIVE");
            }
        } else if ("course".equals(formType)) {
            addField("code", "Course code", false);
            addField("title", "Course title", false);
            addField("credit_hours", "Credit hours", false);
            addDropdownField("program", "Program (optional)");
            addField("description", "Description", false);
            addDropdownField("status", "Status");
            setStaticOptions("status", new String[]{"Active", "Inactive"},
                    new String[]{"ACTIVE", "INACTIVE"});
            if (recordId == 0) setSelectedOption("status", "ACTIVE");
        } else if ("schedule".equals(formType)) {
            addDropdownField("program", "Program");
            addDropdownField("course", "Course");
            addDropdownField("lecturer", "Lecturer");
            addDropdownField("classroom", "Classroom");
            addDropdownField("semester", "Semester");
            addField("academic_year", "Academic year", false);
            addDropdownField("day_of_week", "Day of week");
            addField("start_time", "Start time (HH:MM)", false);
            addField("end_time", "End time (HH:MM)", false);
            setStaticOptions("day_of_week",
                    new String[]{"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"},
                    new String[]{"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"});
            configureTimePicker("start_time");
            configureTimePicker("end_time");
        } else {
            addField("university_id", "University ID", false);
            addField("first_name", "First name", false);
            addField("last_name", "Last name", false);
            addField("email", "Email", true);
            addField("phone_number", "Phone number", false);
            addField("program_id", "Program ID", false);
            addField("admission_year", "Admission year", false);
        }
    }

    private TextInputEditText addField(String key, String label, boolean email) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(label);
        layout.setPadding(0, 8, 0, 8);
        TextInputEditText input = new TextInputEditText(layout.getContext());
        input.setTag(key);
        if (email) input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        layout.addView(input);
        fields.addView(layout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        inputs.put(key, input);
        return input;
    }

    private AutoCompleteTextView addDropdownField(String key, String label) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(label);
        layout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        layout.setPadding(0, 8, 0, 8);
        AutoCompleteTextView input = new AutoCompleteTextView(this);
        input.setTag(key);
        input.setInputType(InputType.TYPE_NULL);
        input.setKeyListener(null);
        input.setThreshold(0);
        layout.addView(input);
        fields.addView(layout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        inputs.put(key, input);
        return input;
    }

    private void setStaticOptions(String key, String[] labels, String[] values) {
        List<String> options = new ArrayList<>();
        Map<String, String> ids = new LinkedHashMap<>();
        for (int i = 0; i < labels.length; i++) {
            options.add(labels[i]);
            ids.put(labels[i], values[i]);
        }
        setDropdownOptions(key, options, ids);
        ((AutoCompleteTextView) inputs.get(key)).setOnItemClickListener((parent, view, position, itemId) -> {
            String label = String.valueOf(parent.getItemAtPosition(position));
            Map<String, String> selected = new LinkedHashMap<>();
            selected.put("id", ids.get(label));
            optionIds.put("selected_" + key, selected);
        });
    }

    private void configureTimePicker(String key) {
        EditText input = inputs.get(key);
        input.setFocusable(false);
        input.setInputType(InputType.TYPE_NULL);
        input.setOnClickListener(v -> {
            java.util.Calendar now = java.util.Calendar.getInstance();
            new TimePickerDialog(this, (picker, hour, minute) ->
                    input.setText(String.format(java.util.Locale.US, "%02d:%02d", hour, minute)),
                    now.get(java.util.Calendar.HOUR_OF_DAY),
                    now.get(java.util.Calendar.MINUTE), true).show();
        });
    }

    private void loadScheduleOptions() {
        progressBar.setVisibility(View.VISIBLE);
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load course, lecturer, room and semester choices.");
                    return;
                }

                scheduleOptions = response.body();
                bindScheduleChoices("program", response.body().get("programs"),
                        item -> item.get("code") + " - " + item.get("name"));
                bindScheduleChoices("course", response.body().get("courses"),
                        item -> item.get("code") + " - " + item.get("title"));
                bindScheduleChoices("lecturer", response.body().get("lecturers"),
                        item -> String.valueOf(item.get("name")));
                bindScheduleChoices("classroom", response.body().get("classrooms"),
                        item -> item.get("building") + " - " + item.get("name"));
                bindScheduleChoices("semester", response.body().get("semesters"),
                        item -> item.get("name") + " - " + item.get("academic_year"));
                ((AutoCompleteTextView) inputs.get("program")).setOnItemClickListener((parent, view, position, id) -> {
                    String label = String.valueOf(parent.getItemAtPosition(position));
                    String selectedProgram = optionIds.get("program").get(label);
                    Map<String, String> selected = new LinkedHashMap<>();
                    selected.put("id", selectedProgram);
                    optionIds.put("selected_program", selected);
                    optionIds.get("course").put("", "");
                    bindCoursesForProgram(selectedProgram);
                    ((AutoCompleteTextView) inputs.get("course")).setText("", false);
                    optionIds.remove("selected_course");
                });
                ((AutoCompleteTextView) inputs.get("semester")).setOnItemClickListener((parent, view, position, id) -> {
                    String label = String.valueOf(parent.getItemAtPosition(position));
                    String semesterId = optionIds.get("semester").get(label);
                    Map<String, String> selected = new LinkedHashMap<>();
                    selected.put("id", semesterId);
                    optionIds.put("selected_semester", selected);
                    Map<String, Object> item = findById(scheduleOptions.get("semesters"), semesterId);
                    if (item != null) inputs.get("academic_year").setText(String.valueOf(item.get("academic_year")));
                });
                if (recordId > 0) loadDetail();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                showError("Network error while loading schedule choices.");
            }
        });
    }

    private void loadCourseOptions() {
        progressBar.setVisibility(View.VISIBLE);
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load department programs.");
                    return;
                }
                scheduleOptions = response.body();
                bindScheduleChoices("program", response.body().get("programs"),
                        item -> item.get("code") + " - " + item.get("name"));
                if (recordId > 0) loadDetail();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                showError("Network error while loading department programs.");
            }
        });
    }

    private interface OptionLabel {
        String label(Map<String, Object> item);
    }

    private void bindScheduleChoices(String key, Object raw, OptionLabel labeler) {
        List<String> labels = new ArrayList<>();
        Map<String, String> ids = new LinkedHashMap<>();
        if (raw instanceof List) {
            for (Object value : (List<?>) raw) {
                if (!(value instanceof Map)) continue;
                Map<String, Object> item = (Map<String, Object>) value;
                String label = labeler.label(item);
                labels.add(label);
                ids.put(label, String.valueOf(item.get("id")));
            }
        }
        setDropdownOptions(key, labels, ids);
        ((AutoCompleteTextView) inputs.get(key)).setOnItemClickListener((parent, view, position, id) -> {
            String label = String.valueOf(parent.getItemAtPosition(position));
            optionIds.put("selected_" + key, new LinkedHashMap<>());
            optionIds.get("selected_" + key).put("id", ids.get(label));
        });
    }

    private void bindCoursesForProgram(String programId) {
        List<String> labels = new ArrayList<>();
        Map<String, String> ids = new LinkedHashMap<>();
        Object raw = scheduleOptions.get("courses");
        if (raw instanceof List) {
            for (Object value : (List<?>) raw) {
                if (!(value instanceof Map)) continue;
                Map<String, Object> item = (Map<String, Object>) value;
                String itemProgram = item.get("program_id") == null
                        ? "" : String.valueOf(item.get("program_id"));
                if (programId != null && !programId.isEmpty() && !programId.equals(itemProgram)) continue;
                String label = item.get("code") + " - " + item.get("title");
                labels.add(label);
                ids.put(label, String.valueOf(item.get("id")));
            }
        }
        setDropdownOptions("course", labels, ids);
        ((AutoCompleteTextView) inputs.get("course")).setOnItemClickListener((parent, view, position, id) -> {
            String label = String.valueOf(parent.getItemAtPosition(position));
            Map<String, String> selected = new LinkedHashMap<>();
            selected.put("id", ids.get(label));
            optionIds.put("selected_course", selected);
            Map<String, Object> course = findById(scheduleOptions.get("courses"), ids.get(label));
            if (course != null && course.get("program_id") != null) {
                setSelectedOption("program", String.valueOf(course.get("program_id")));
            }
        });
    }

    private void setDropdownOptions(String key, List<String> labels, Map<String, String> ids) {
        optionIds.put(key, ids);
        AutoCompleteTextView input = (AutoCompleteTextView) inputs.get(key);
        input.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
    }

    private void setSelectedOption(String key, String id) {
        Map<String, String> ids = optionIds.get(key);
        if (ids == null) return;
        for (Map.Entry<String, String> entry : ids.entrySet()) {
            if (id.equals(entry.getValue())) {
                ((AutoCompleteTextView) inputs.get(key)).setText(entry.getKey(), false);
                Map<String, String> selected = new LinkedHashMap<>();
                selected.put("id", id);
                optionIds.put("selected_" + key, selected);
                return;
            }
        }
    }

    private Map<String, Object> findById(Object raw, String id) {
        if (raw instanceof List && id != null) {
            for (Object value : (List<?>) raw) {
                if (value instanceof Map && id.equals(String.valueOf(((Map<?, ?>) value).get("id")))) {
                    return (Map<String, Object>) value;
                }
            }
        }
        return null;
    }

    private void loadDetail() {
        progressBar.setVisibility(View.VISIBLE);
        Call<Map<String, Object>> call = null;
        if ("lecturer".equals(formType)) call = api.getDepartmentHeadLecturer(token, recordId);
        else if ("program".equals(formType)) call = api.getDepartmentHeadProgram(token, recordId);
        else if ("course".equals(formType)) call = api.getDepartmentHeadCourse(token, recordId);
        else if ("schedule".equals(formType)) call = api.getDepartmentHeadSchedule(token, recordId);
        else call = api.getDepartmentHeadStudent(token, recordId);
        if (call == null) return;
        call.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                progressBar.setVisibility(View.GONE);
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Unable to load record.");
                    return;
                }
                for (Map.Entry<String, EditText> entry : inputs.entrySet()) {
                    Object value = response.body().get(entry.getKey());
                    if ("course".equals(formType) && "program".equals(entry.getKey())) {
                        value = response.body().get("program_id");
                    }
                    if ("schedule".equals(formType) && "program".equals(entry.getKey())) continue;
                    if (("schedule".equals(formType) || "course".equals(formType))
                            && optionIds.containsKey("selected_" + entry.getKey())) continue;
                    if (("schedule".equals(formType) || "course".equals(formType))
                            && optionIds.containsKey(entry.getKey())) {
                        setSelectedOption(entry.getKey(), value == null ? "" : String.valueOf(value));
                        continue;
                    }
                    if (optionIds.containsKey(entry.getKey())) {
                        setSelectedOption(entry.getKey(), value == null ? "" : String.valueOf(value));
                        continue;
                    }
                    if (value != null) entry.getValue().setText(String.valueOf(value));
                }
                if ("schedule".equals(formType)) {
                    Object courseId = response.body().get("course");
                    Map<String, Object> course = findById(scheduleOptions.get("courses"),
                            courseId == null ? null : String.valueOf(courseId));
                    if (course != null && course.get("program_id") != null) {
                        setSelectedOption("program", String.valueOf(course.get("program_id")));
                    }
                    for (String key : new String[]{"start_time", "end_time"}) {
                        EditText input = inputs.get(key);
                        if (input.getText() != null && input.getText().length() >= 5) {
                            input.setText(input.getText().toString().substring(0, 5));
                        }
                    }
                }
            }
            @Override
            public void onFailure(Call<Map<String,Object>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                showError("Network error. Check the server connection.");
            }
        });
    }

    private Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        for (Map.Entry<String, EditText> entry : inputs.entrySet()) {
            if ("schedule".equals(formType) && "program".equals(entry.getKey())) continue;
            String value = entry.getValue().getText() == null
                    ? "" : entry.getValue().getText().toString().trim();
            Map<String, String> selected = optionIds.get("selected_" + entry.getKey());
            Map<String, String> choices = optionIds.get(entry.getKey());
            if (selected != null && selected.containsKey("id")) {
                body.put(entry.getKey(), selected.get("id"));
            } else if (choices != null && choices.containsKey(value)) {
                body.put(entry.getKey(), choices.get(value));
            } else if (!value.isEmpty()) {
                body.put(entry.getKey(), value);
            }
        }
        return body;
    }

    private void save() {
        Map<String, Object> body = body();
        if ("student".equals(formType) && !body.containsKey("university_id")) {
            showError("University ID is required.");
            return;
        }
        if ("student".equals(formType) && recordId == 0 &&
                (!body.containsKey("first_name") || !body.containsKey("last_name"))) {
            showError("First name and last name are required.");
            return;
        }
        if ("schedule".equals(formType)) {
            String start = body.get("start_time") == null ? "" : String.valueOf(body.get("start_time"));
            String end = body.get("end_time") == null ? "" : String.valueOf(body.get("end_time"));
            for (String key : new String[]{"course", "lecturer", "classroom", "semester", "day_of_week"}) {
                Map<String, String> choices = optionIds.get(key);
                String selectedValue = String.valueOf(body.get(key));
                if (!body.containsKey(key) || choices == null
                        || !choices.containsValue(selectedValue)) {
                    showError("Choose a valid " + key.replace('_', ' ') + " from the list.");
                    return;
                }
            }
            String timeError = DepartmentHeadScheduleValidation.validateTimeRange(start, end);
            if (timeError != null) {
                showError(timeError);
                return;
            }
            if (!body.containsKey("academic_year")) {
                showError("Academic year is required. Choose a semester.");
                return;
            }
        }
        Map<String, String> programs = optionIds.get("program");
        if ("course".equals(formType) && body.containsKey("program")
                && (programs == null || !programs.containsValue(String.valueOf(body.get("program"))))) {
            showError("Choose a program from the department list.");
            return;
        }
        for (String key : new String[]{"credit_hours", "duration_years", "admission_year", "program", "program_id",
                "course", "lecturer", "classroom", "semester"}) {
            if (body.containsKey(key)) {
                try {
                    body.put(key, Integer.parseInt(String.valueOf(body.get(key))));
                } catch (NumberFormatException ignored) {}
            }
        }
        progressBar.setVisibility(View.VISIBLE);
        findViewById(R.id.btnDepartmentFormSave).setEnabled(false);
        Call<Map<String, Object>> call = saveCall(body);
        if (call == null) {
            progressBar.setVisibility(View.GONE);
            findViewById(R.id.btnDepartmentFormSave).setEnabled(true);
            showError("Unsupported form.");
            return;
        }
        call.enqueue(new Callback<Map<String,Object>>() {
            @Override
            public void onResponse(Call<Map<String,Object>> call, Response<Map<String,Object>> response) {
                progressBar.setVisibility(View.GONE);
                findViewById(R.id.btnDepartmentFormSave).setEnabled(true);
                if (!response.isSuccessful()) {
                    showError(apiError(response));
                    return;
                }
                Toast.makeText(DepartmentHeadGenericFormActivity.this, "Saved successfully.", Toast.LENGTH_SHORT).show();
                finish();
            }
            @Override
            public void onFailure(Call<Map<String,Object>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                findViewById(R.id.btnDepartmentFormSave).setEnabled(true);
                showError("Network error. The record was not saved.");
            }
        });
    }

    private Call<Map<String,Object>> saveCall(Map<String,Object> body) {
        if ("lecturer".equals(formType)) {
            return recordId > 0
                    ? api.patchDepartmentHeadLecturer(token, recordId, body)
                    : api.createDepartmentHeadLecturer(token, body);
        }
        if ("program".equals(formType)) {
            return recordId > 0
                    ? api.patchDepartmentHeadProgram(token, recordId, body)
                    : api.createDepartmentHeadProgram(token, body);
        }
        if ("course".equals(formType)) {
            return recordId > 0
                    ? api.patchDepartmentHeadCourse(token, recordId, body)
                    : api.createDepartmentHeadCourse(token, body);
        }
        if ("schedule".equals(formType)) {
            return recordId > 0
                    ? api.patchDepartmentHeadSchedule(token, recordId, body)
                    : api.createDepartmentHeadSchedule(token, body);
        }
        return recordId > 0
                ? api.patchDepartmentHeadStudent(token, recordId, body)
                : api.createDepartmentHeadStudent(token, body);
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private String apiError(Response<?> response) {
        if (response.errorBody() == null) return "Save failed (HTTP " + response.code() + ").";
        try {
            org.json.JSONObject errors = new org.json.JSONObject(response.errorBody().string());
            java.util.Iterator<String> keys = errors.keys();
            StringBuilder message = new StringBuilder("Validation failed: ");
            while (keys.hasNext()) {
                String key = keys.next();
                if (message.length() > 19) message.append("; ");
                message.append(key).append(": ").append(errors.opt(key));
            }
            return message.toString();
        } catch (IOException | JSONException ex) {
            return "Save failed (HTTP " + response.code() + ").";
        }
    }
}
