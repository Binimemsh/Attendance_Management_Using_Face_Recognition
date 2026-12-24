package com.dbu.attendance_managment;

import android.app.TimePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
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
import com.dbu.attendance_managment.models.AdminModels;
import com.dbu.attendance_managment.models.User;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminAcademicModuleActivity extends AppCompatActivity {
    private static final int USER_PAGE_SIZE = 100;
    private static final String[] DAY_LABELS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };
    private static final String[] DAY_VALUES = {
            "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"
    };

    private enum Module {
        COURSE,
        CLASSROOM,
        SCHEDULE,
        ASSIGNMENT
    }

    private static final class Choice {
        final String label;
        final String value;

        Choice(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    private static final class DisplayRecord {
        final String title;
        final String subtitle;
        final String details;
        final String status;
        final Object record;

        DisplayRecord(String title, String subtitle, String details, String status, Object record) {
            this.title = title;
            this.subtitle = subtitle;
            this.details = details;
            this.status = status;
            this.record = record;
        }
    }

    private final List<AcademicModels.Course> courses = new ArrayList<>();
    private final List<AcademicModels.Department> departments = new ArrayList<>();
    private final List<AcademicModels.Program> programs = new ArrayList<>();
    private final List<AcademicModels.Semester> semesters = new ArrayList<>();
    private final List<AcademicModels.Classroom> classrooms = new ArrayList<>();
    private final List<AcademicModels.Schedule> schedules = new ArrayList<>();
    private final List<AcademicModels.LecturerAssignment> assignments = new ArrayList<>();
    private final List<User> lecturers = new ArrayList<>();
    private final List<Call<?>> optionCalls = new ArrayList<>();

    private Module module;
    private TokenManager tokenManager;
    private Call<?> listCall;
    private Call<Map<String, Object>> saveCall;
    private Call<Void> deleteCall;
    private ProgressBar progress;
    private LinearLayout recordList;
    private TextView countText;
    private TextView emptyState;
    private EditText searchInput;
    private MaterialButton addButton;
    private Object formRecord;
    private int pendingOptionRequests;
    private String optionError;
    private String loadError;
    private boolean loadingOptions;
    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_academic_module);
        tokenManager = new TokenManager(this);
        progress = findViewById(R.id.progressAcademicRecords);
        recordList = findViewById(R.id.llAcademicRecordList);
        countText = findViewById(R.id.tvAcademicRecordCount);
        emptyState = findViewById(R.id.tvAcademicRecordEmptyState);
        searchInput = findViewById(R.id.etAcademicModuleSearch);
        addButton = findViewById(R.id.btnCreateAcademicRecord);

        MaterialToolbar toolbar = findViewById(R.id.toolbarAcademicModule);
        toolbar.setNavigationOnClickListener(view -> finish());

        String entity = getIntent().getStringExtra(AcademicManagementActivity.EXTRA_ENTITY);
        if ("Course".equalsIgnoreCase(entity)) {
            module = Module.COURSE;
            toolbar.setTitle("Course Management");
            toolbar.setSubtitle("Catalog, curriculum and course status");
            addButton.setText("Add course");
        } else if ("Classroom".equalsIgnoreCase(entity)) {
            module = Module.CLASSROOM;
            toolbar.setTitle("Classroom Management");
            toolbar.setSubtitle("Learning spaces, capacity and availability");
            addButton.setText("Add classroom");
        } else if ("Schedule".equalsIgnoreCase(entity)
                || "Class Schedule".equalsIgnoreCase(entity)) {
            module = Module.SCHEDULE;
            toolbar.setTitle("Class Schedule");
            toolbar.setSubtitle("Course, lecturer, room and weekly time");
            addButton.setText("Add schedule");
        } else if ("Lecturer Assignment".equalsIgnoreCase(entity)) {
            module = Module.ASSIGNMENT;
            toolbar.setTitle("Lecturer Assignments");
            toolbar.setSubtitle("Manage lecturer course allocations");
            addButton.setText("Assign lecturer");
        } else {
            Toast.makeText(this, "Unknown academic module.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        addButton.setOnClickListener(view -> loadFormOptions(null));
        findViewById(R.id.btnRefreshAcademicRecords).setOnClickListener(view -> loadRecords());
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {
                renderRecords();
            }

            @Override
            public void afterTextChanged(Editable value) {}
        });
        loadRecords();
    }

    private void loadRecords() {
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        if (listCall != null) listCall.cancel();
        loadError = null;
        progress.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        String authorization = "Bearer " + accessToken;

        if (module == Module.COURSE) {
            Call<List<AcademicModels.Course>> call =
                    RetrofitClient.getApiService(this).getCourses(authorization);
            listCall = call;
            call.enqueue(new Callback<List<AcademicModels.Course>>() {
                @Override
                public void onResponse(Call<List<AcademicModels.Course>> c,
                                       Response<List<AcademicModels.Course>> response) {
                    receiveList(response, courses);
                }

                @Override
                public void onFailure(Call<List<AcademicModels.Course>> c, Throwable error) {
                    receiveListFailure(c, "Network error while loading courses: " + error.getMessage());
                }
            });
        } else if (module == Module.CLASSROOM) {
            Call<List<AcademicModels.Classroom>> call =
                    RetrofitClient.getApiService(this).getClassrooms(authorization);
            listCall = call;
            call.enqueue(new Callback<List<AcademicModels.Classroom>>() {
                @Override
                public void onResponse(Call<List<AcademicModels.Classroom>> c,
                                       Response<List<AcademicModels.Classroom>> response) {
                    receiveList(response, classrooms);
                }

                @Override
                public void onFailure(Call<List<AcademicModels.Classroom>> c, Throwable error) {
                    receiveListFailure(c,
                            "Network error while loading classrooms: " + error.getMessage());
                }
            });
        } else if (module == Module.SCHEDULE) {
            Call<List<AcademicModels.Schedule>> call =
                    RetrofitClient.getApiService(this).getSchedules(authorization);
            listCall = call;
            call.enqueue(new Callback<List<AcademicModels.Schedule>>() {
                @Override
                public void onResponse(Call<List<AcademicModels.Schedule>> c,
                                       Response<List<AcademicModels.Schedule>> response) {
                    receiveList(response, schedules);
                }

                @Override
                public void onFailure(Call<List<AcademicModels.Schedule>> c, Throwable error) {
                    receiveListFailure(c, "Network error while loading schedules: " + error.getMessage());
                }
            });
        } else {
            Call<List<AcademicModels.LecturerAssignment>> call =
                    RetrofitClient.getApiService(this).getAssignments(authorization);
            listCall = call;
            call.enqueue(new Callback<List<AcademicModels.LecturerAssignment>>() {
                @Override
                public void onResponse(Call<List<AcademicModels.LecturerAssignment>> c,
                                       Response<List<AcademicModels.LecturerAssignment>> response) {
                    receiveList(response, assignments);
                }

                @Override
                public void onFailure(Call<List<AcademicModels.LecturerAssignment>> c, Throwable error) {
                    receiveListFailure(c,
                            "Network error while loading lecturer assignments: " + error.getMessage());
                }
            });
        }
    }

    private <T> void receiveList(Response<List<T>> response, List<T> destination) {
        if (isFinishing()) return;
        progress.setVisibility(View.GONE);
        if (response.code() == 401 || response.code() == 403) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        if (!response.isSuccessful() || response.body() == null) {
            showListError("Unable to load records: " + response.message());
            return;
        }
        loadError = null;
        destination.clear();
        destination.addAll(response.body());
        renderRecords();
    }

    private void receiveListFailure(Call<?> call, String message) {
        if (isFinishing() || call.isCanceled()) return;
        progress.setVisibility(View.GONE);
        showListError(message);
    }

    private void renderRecords() {
        recordList.removeAllViews();
        if (loadError != null) {
            emptyState.setText(loadError);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        String query = searchInput.getText() == null
                ? "" : searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<DisplayRecord> displayRecords = displayRecords();
        int visibleCount = 0;
        for (DisplayRecord record : displayRecords) {
            String searchText = (record.title + " " + record.subtitle + " "
                    + record.details + " " + record.status).toLowerCase(Locale.ROOT);
            if (!searchText.contains(query)) continue;
            View row = LayoutInflater.from(this)
                    .inflate(R.layout.item_admin_academic_record, recordList, false);
            bindRecordRow(row, record);
            recordList.addView(row);
            visibleCount++;
        }

        countText.setText(moduleTitle() + " (" + displayRecords.size() + ")");
        if (visibleCount == 0) {
            emptyState.setText(displayRecords.isEmpty()
                    ? "No records yet. Use the button above to add one."
                    : "No records match your search.");
            emptyState.setVisibility(View.VISIBLE);
        } else {
            emptyState.setVisibility(View.GONE);
        }
    }

    private List<DisplayRecord> displayRecords() {
        List<DisplayRecord> records = new ArrayList<>();
        if (module == Module.COURSE) {
            for (AcademicModels.Course course : courses) {
                String department = hasText(course.departmentName)
                        ? course.departmentName : "Department-wide";
                String program = hasText(course.programName)
                        ? course.programName : "All programs";
                records.add(new DisplayRecord(
                        value(course.code) + "  ·  " + value(course.title),
                        department + "  ·  " + program,
                        course.creditHours + " credit hours",
                        value(course.status),
                        course));
            }
        } else if (module == Module.CLASSROOM) {
            for (AcademicModels.Classroom classroom : classrooms) {
                records.add(new DisplayRecord(
                        value(classroom.name),
                        combineDetails(classroom.building, roomTypeLabel(classroom.roomType)),
                        classroom.capacity + " seats",
                        classroom.isAvailable ? "AVAILABLE" : "UNAVAILABLE",
                        classroom));
            }
        } else if (module == Module.SCHEDULE) {
            for (AcademicModels.Schedule schedule : schedules) {
                records.add(new DisplayRecord(
                        value(schedule.courseCode) + "  ·  " + value(schedule.courseTitle),
                        dayLabel(schedule.dayOfWeek) + "  ·  " + formatTime(schedule.startTime)
                                + "–" + formatTime(schedule.endTime),
                        combineDetails(schedule.lecturerName, schedule.classroomLabel,
                                schedule.semesterLabel),
                        "",
                        schedule));
            }
        } else {
            for (AcademicModels.LecturerAssignment assignment : assignments) {
                records.add(new DisplayRecord(
                        value(assignment.courseCode) + "  ·  " + value(assignment.courseTitle),
                        value(assignment.lecturerName) + "  ·  " + value(assignment.lecturerStaffId),
                        combineDetails(assignment.semesterLabel, assignment.academicYear),
                        value(assignment.status),
                        assignment));
            }
        }
        return records;
    }

    private void bindRecordRow(View row, DisplayRecord record) {
        TextView title = row.findViewById(R.id.tvAcademicRecordTitle);
        TextView subtitle = row.findViewById(R.id.tvAcademicRecordSubtitle);
        TextView details = row.findViewById(R.id.tvAcademicRecordDetails);
        TextView status = row.findViewById(R.id.tvAcademicRecordStatus);
        MaterialButton edit = row.findViewById(R.id.btnEditAcademicRecord);
        MaterialButton delete = row.findViewById(R.id.btnDeleteAcademicRecord);
        title.setText(record.title);
        subtitle.setText(record.subtitle);
        details.setText(record.details);

        if (hasText(record.status)) {
            status.setVisibility(View.VISIBLE);
            bindStatus(status, record.status);
        } else {
            status.setVisibility(View.GONE);
        }

        View.OnClickListener editListener = view -> loadFormOptions(record.record);
        row.setOnClickListener(editListener);
        edit.setOnClickListener(editListener);
        delete.setOnClickListener(view -> confirmDelete(record.record));
    }

    private void confirmDelete(Object record) {
        int id = recordId(record);
        if (id <= 0) {
            showMessage("Unable to identify this record.");
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete " + singularModuleName() + "?")
                .setMessage("This action cannot be undone. Records with academic history may be protected.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteRecord(id))
                .show();
    }

    private int recordId(Object record) {
        if (record instanceof AcademicModels.Course) return ((AcademicModels.Course) record).id;
        if (record instanceof AcademicModels.Classroom) {
            return ((AcademicModels.Classroom) record).id;
        }
        if (record instanceof AcademicModels.Schedule) return ((AcademicModels.Schedule) record).id;
        if (record instanceof AcademicModels.LecturerAssignment) {
            return ((AcademicModels.LecturerAssignment) record).id;
        }
        return 0;
    }

    private void deleteRecord(int id) {
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        String entity = module == Module.COURSE ? "courses"
                : module == Module.CLASSROOM ? "classrooms"
                : module == Module.SCHEDULE ? "schedules" : "assignments";
        deleteCall = RetrofitClient.getApiService(this)
                .deleteAcademic("Bearer " + accessToken, entity, id);
        deleteCall.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (isFinishing()) return;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(AdminAcademicModuleActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    showMessage("Unable to delete record: " + responseError(response));
                    return;
                }
                showMessage("Record deleted.");
                loadRecords();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable error) {
                if (call.isCanceled()) return;
                progress.setVisibility(View.GONE);
                showMessage("Network error while deleting: " + error.getMessage());
            }
        });
    }

    private void bindStatus(TextView statusView, String status) {
        String normalized = value(status).toUpperCase(Locale.ROOT);
        int backgroundColor;
        int textColor;
        if ("ACTIVE".equals(normalized) || "ASSIGNED".equals(normalized)
                || "AVAILABLE".equals(normalized)) {
            backgroundColor = R.color.status_success_bg;
            textColor = R.color.status_success;
        } else {
            backgroundColor = R.color.surface_subtle;
            textColor = R.color.ink_secondary;
        }
        statusView.setText(capitalize(normalized));
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(this, backgroundColor));
        background.setCornerRadius(dp(24));
        statusView.setBackground(background);
        statusView.setTextColor(ContextCompat.getColor(this, textColor));
    }

    private void loadFormOptions(Object record) {
        if (loadingOptions) return;
        if (module == Module.CLASSROOM) {
            showForm(record);
            return;
        }
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }

        loadingOptions = true;
        formRecord = record;
        optionError = null;
        optionCalls.clear();
        pendingOptionRequests = module == Module.COURSE ? 2 : (module == Module.SCHEDULE ? 4 : 3);
        addButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        String authorization = "Bearer " + accessToken;

        if (module == Module.COURSE) {
            requestDepartments(authorization);
            requestPrograms(authorization);
        } else {
            requestCourses(authorization);
            requestSemesters(authorization);
            requestLecturers(authorization, 1, new ArrayList<>());
            if (module == Module.SCHEDULE) requestClassrooms(authorization);
        }
    }

    private void requestDepartments(String authorization) {
        Call<List<AcademicModels.Department>> call =
                RetrofitClient.getApiService(this).getDepartments(authorization);
        optionCalls.add(call);
        call.enqueue(new Callback<List<AcademicModels.Department>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Department>> c,
                                   Response<List<AcademicModels.Department>> response) {
                if (!acceptOptionResponse(response, "departments")) return;
                departments.clear();
                departments.addAll(response.body());
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Department>> c, Throwable error) {
                completeOptionRequest("Network error while loading departments.");
            }
        });
    }

    private void requestPrograms(String authorization) {
        Call<List<AcademicModels.Program>> call =
                RetrofitClient.getApiService(this).getPrograms(authorization, null);
        optionCalls.add(call);
        call.enqueue(new Callback<List<AcademicModels.Program>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Program>> c,
                                   Response<List<AcademicModels.Program>> response) {
                if (!acceptOptionResponse(response, "programs")) return;
                programs.clear();
                programs.addAll(response.body());
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Program>> c, Throwable error) {
                completeOptionRequest("Network error while loading programs.");
            }
        });
    }

    private void requestCourses(String authorization) {
        Call<List<AcademicModels.Course>> call =
                RetrofitClient.getApiService(this).getCourses(authorization);
        optionCalls.add(call);
        call.enqueue(new Callback<List<AcademicModels.Course>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Course>> c,
                                   Response<List<AcademicModels.Course>> response) {
                if (!acceptOptionResponse(response, "courses")) return;
                courses.clear();
                courses.addAll(response.body());
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Course>> c, Throwable error) {
                completeOptionRequest("Network error while loading courses.");
            }
        });
    }

    private void requestSemesters(String authorization) {
        Call<List<AcademicModels.Semester>> call =
                RetrofitClient.getApiService(this).getSemesters(authorization);
        optionCalls.add(call);
        call.enqueue(new Callback<List<AcademicModels.Semester>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Semester>> c,
                                   Response<List<AcademicModels.Semester>> response) {
                if (!acceptOptionResponse(response, "semesters")) return;
                semesters.clear();
                semesters.addAll(response.body());
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Semester>> c, Throwable error) {
                completeOptionRequest("Network error while loading semesters.");
            }
        });
    }

    private void requestClassrooms(String authorization) {
        Call<List<AcademicModels.Classroom>> call =
                RetrofitClient.getApiService(this).getClassrooms(authorization);
        optionCalls.add(call);
        call.enqueue(new Callback<List<AcademicModels.Classroom>>() {
            @Override
            public void onResponse(Call<List<AcademicModels.Classroom>> c,
                                   Response<List<AcademicModels.Classroom>> response) {
                if (!acceptOptionResponse(response, "classrooms")) return;
                classrooms.clear();
                classrooms.addAll(response.body());
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<List<AcademicModels.Classroom>> c, Throwable error) {
                completeOptionRequest("Network error while loading classrooms.");
            }
        });
    }

    private void requestLecturers(String authorization, int page, List<User> loadedUsers) {
        Call<AdminModels.UserPage> call = RetrofitClient.getApiService(this).getAdminUsers(
                authorization, "", "LECTURER", "", "", null, page, USER_PAGE_SIZE);
        optionCalls.add(call);
        call.enqueue(new Callback<AdminModels.UserPage>() {
            @Override
            public void onResponse(Call<AdminModels.UserPage> c,
                                   Response<AdminModels.UserPage> response) {
                if (!acceptOptionResponse(response, "lecturers")) return;
                AdminModels.UserPage result = response.body();
                if (result.results != null) loadedUsers.addAll(result.results);
                if (page * USER_PAGE_SIZE < result.count) {
                    requestLecturers(authorization, page + 1, loadedUsers);
                    return;
                }
                lecturers.clear();
                for (User user : loadedUsers) {
                    if (user.getLecturerProfile() != null
                            && user.getLecturerProfile().getProfileId() > 0) {
                        lecturers.add(user);
                    }
                }
                completeOptionRequest(null);
            }

            @Override
            public void onFailure(Call<AdminModels.UserPage> c, Throwable error) {
                completeOptionRequest("Network error while loading lecturers.");
            }
        });
    }

    private boolean acceptOptionResponse(Response<?> response, String label) {
        if (isFinishing()) return false;
        if (response.code() == 401 || response.code() == 403) {
            AuthHelper.logout(this, tokenManager);
            completeOptionRequest("Session expired. Sign in again.");
            return false;
        }
        if (!response.isSuccessful() || response.body() == null) {
            completeOptionRequest("Unable to load " + label + ": " + response.message());
            return false;
        }
        return true;
    }

    private void completeOptionRequest(String error) {
        if (isFinishing() || !loadingOptions) return;
        if (error != null && optionError == null) optionError = error;
        pendingOptionRequests--;
        if (pendingOptionRequests > 0) return;

        loadingOptions = false;
        progress.setVisibility(View.GONE);
        addButton.setEnabled(true);
        if (optionError != null) {
            showMessage("Unable to open the form: " + optionError);
            return;
        }
        showForm(formRecord);
    }

    private void showForm(Object record) {
        if (module == Module.SCHEDULE
                && (courses.isEmpty() || lecturers.isEmpty() || classrooms.isEmpty() || semesters.isEmpty())) {
            showMessage("Add courses, lecturers, classrooms and semesters before creating schedules.");
            return;
        }
        if (module == Module.ASSIGNMENT
                && (courses.isEmpty() || lecturers.isEmpty() || semesters.isEmpty())) {
            showMessage("Add courses, lecturers and semesters before assigning lecturers.");
            return;
        }
        if (module == Module.COURSE) {
            showCourseForm((AcademicModels.Course) record);
        } else if (module == Module.CLASSROOM) {
            showClassroomForm((AcademicModels.Classroom) record);
        } else if (module == Module.SCHEDULE) {
            showScheduleForm((AcademicModels.Schedule) record);
        } else {
            showAssignmentForm((AcademicModels.LecturerAssignment) record);
        }
    }

    private void showCourseForm(AcademicModels.Course course) {
        boolean creating = course == null;
        LinearLayout form = createFormContainer();
        TextInputEditText codeInput = addTextField(form, "Course code", "Example: CS101",
                InputType.TYPE_CLASS_TEXT, true);
        TextInputEditText titleInput = addTextField(form, "Course title", null,
                InputType.TYPE_CLASS_TEXT, true);
        TextInputEditText creditInput = addTextField(form, "Credit hours", "Enter a positive number",
                InputType.TYPE_CLASS_NUMBER, true);

        SelectionField departmentField = addSelectionField(
                form, "Department", "Optional; choose the owning department.", true);
        SelectionField programField = addSelectionField(
                form, "Program", "Optional; filtered to the selected department.", true);
        SelectionField statusField = addSelectionField(form, "Status", null, false);
        TextInputEditText descriptionInput = addTextField(form, "Description", "Optional",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, false);
        descriptionInput.setMinLines(3);
        descriptionInput.setGravity(Gravity.TOP);

        departmentField.setChoices(departmentChoices(),
                creating ? "" : integerValue(course.departmentId));
        programField.setChoices(programChoices(departmentField.getValue()),
                creating ? "" : integerValue(course.programId));
        departmentField.setOnSelectionChanged(value -> {
            String selectedProgram = programField.getValue();
            programField.setChoices(programChoices(value), selectedProgram);
        });
        statusField.setChoices(Arrays.asList(
                new Choice("Active", "ACTIVE"), new Choice("Inactive", "INACTIVE")),
                creating ? "ACTIVE" : value(course.status));

        if (!creating) {
            codeInput.setText(value(course.code));
            titleInput.setText(value(course.title));
            creditInput.setText(String.valueOf(course.creditHours));
            descriptionInput.setText(value(course.description));
        } else {
            creditInput.setText("3");
        }

        showFormDialog(creating ? "Add course" : "Edit course", form, creating ? "Create" : "Save",
                () -> {
                    String code = text(codeInput);
                    String title = text(titleInput);
                    String credits = text(creditInput);
                    if (code.isEmpty()) return fieldError(codeInput, "Course code is required.");
                    if (title.isEmpty()) return fieldError(titleInput, "Course title is required.");
                    int creditHours;
                    try {
                        creditHours = Integer.parseInt(credits);
                    } catch (NumberFormatException error) {
                        return fieldError(creditInput, "Enter valid credit hours.");
                    }
                    if (creditHours < 1) return fieldError(creditInput, "Credit hours must be at least 1.");
                    if (!statusField.hasSelection()) {
                        statusField.setError("Choose a course status.");
                        return false;
                    }

                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("code", code);
                    body.put("title", title);
                    body.put("credit_hours", creditHours);
                    body.put("description", text(descriptionInput));
                    body.put("status", statusField.getValue());
                    putOptionalRelationship(body, "department", departmentField.getValue(), creating);
                    putOptionalRelationship(body, "program", programField.getValue(), creating);
                    saveRecord(creating ? 0 : course.id, body);
                    return true;
                });
    }

    private void showClassroomForm(AcademicModels.Classroom classroom) {
        boolean creating = classroom == null;
        LinearLayout form = createFormContainer();
        TextInputEditText nameInput = addTextField(form, "Room name",
                "Example: B-101", InputType.TYPE_CLASS_TEXT, true);
        TextInputEditText buildingInput = addTextField(form, "Building",
                "Enter the building name or code.", InputType.TYPE_CLASS_TEXT, true);
        TextInputEditText capacityInput = addTextField(form, "Seating capacity",
                "Enter the number of seats.", InputType.TYPE_CLASS_NUMBER, true);
        SelectionField typeField = addSelectionField(form, "Room type", null, false);
        SelectionField availabilityField = addSelectionField(
                form, "Availability", "Unavailable rooms cannot be scheduled.", false);

        typeField.setChoices(roomTypeChoices(),
                creating ? "LECTURE" : value(classroom.roomType));
        availabilityField.setChoices(Arrays.asList(
                new Choice("Available", "true"),
                new Choice("Unavailable", "false")),
                creating || classroom.isAvailable ? "true" : "false");

        if (creating) {
            capacityInput.setText("50");
        } else {
            nameInput.setText(value(classroom.name));
            buildingInput.setText(value(classroom.building));
            capacityInput.setText(String.valueOf(classroom.capacity));
        }

        showFormDialog(creating ? "Add classroom" : "Edit classroom", form,
                creating ? "Create classroom" : "Save changes", () -> {
                    String name = text(nameInput);
                    String building = text(buildingInput);
                    String capacityText = text(capacityInput);
                    if (name.isEmpty()) return fieldError(nameInput, "Room name is required.");
                    if (building.isEmpty()) return fieldError(buildingInput, "Building is required.");

                    int capacity;
                    try {
                        capacity = Integer.parseInt(capacityText);
                    } catch (NumberFormatException error) {
                        return fieldError(capacityInput, "Enter a valid seating capacity.");
                    }
                    if (capacity < 1) {
                        return fieldError(capacityInput, "Capacity must be at least one seat.");
                    }
                    if (!typeField.hasSelection()) {
                        typeField.setError("Choose a room type.");
                        return false;
                    }
                    if (!availabilityField.hasSelection()) {
                        availabilityField.setError("Choose the room availability.");
                        return false;
                    }

                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("name", name);
                    body.put("building", building);
                    body.put("capacity", capacity);
                    body.put("room_type", typeField.getValue());
                    body.put("is_available", Boolean.parseBoolean(availabilityField.getValue()));
                    saveRecord(creating ? 0 : classroom.id, body);
                    return true;
                });
    }

    private void showScheduleForm(AcademicModels.Schedule schedule) {
        boolean creating = schedule == null;
        LinearLayout form = createFormContainer();
        SelectionField courseField = addSelectionField(form, "Course", null, false);
        SelectionField lecturerField = addSelectionField(form, "Lecturer", null, false);
        SelectionField classroomField = addSelectionField(form, "Classroom", null, false);
        SelectionField semesterField = addSelectionField(form, "Semester", null, false);
        TextInputEditText yearInput = addTextField(form, "Academic year",
                "Filled automatically from the selected semester.", InputType.TYPE_CLASS_TEXT, true);
        yearInput.setFocusable(false);
        SelectionField dayField = addSelectionField(form, "Day of week", null, false);
        TextInputEditText startInput = addTimeField(form, "Start time", schedule == null ? null : schedule.startTime);
        TextInputEditText endInput = addTimeField(form, "End time", schedule == null ? null : schedule.endTime);

        courseField.setChoices(courseChoices(), creating ? "" : integerValue(schedule.course));
        lecturerField.setChoices(lecturerChoices(), creating ? "" : integerValue(schedule.lecturer));
        classroomField.setChoices(classroomChoices(), creating ? "" : integerValue(schedule.classroom));
        semesterField.setChoices(semesterChoices(), creating ? "" : integerValue(schedule.semester));
        dayField.setChoices(dayChoices(), creating ? "" : value(schedule.dayOfWeek));
        semesterField.setOnSelectionChanged(value -> {
            AcademicModels.Semester selected = findSemester(value);
            yearInput.setText(selected == null ? "" : value(selected.academicYear));
        });
        if (!creating) yearInput.setText(value(schedule.academicYear));

        showFormDialog(creating ? "Create class schedule" : "Edit class schedule", form,
                creating ? "Create schedule" : "Save", () -> {
                    SelectionField[] required = {courseField, lecturerField, classroomField,
                            semesterField, dayField};
                    for (SelectionField field : required) {
                        if (!field.hasSelection()) {
                            field.setError("Choose an option from the list.");
                            return false;
                        }
                    }
                    String start = text(startInput);
                    String end = text(endInput);
                    if (start.isEmpty()) return fieldError(startInput, "Choose a start time.");
                    if (end.isEmpty()) return fieldError(endInput, "Choose an end time.");
                    if (end.compareTo(start) <= 0) {
                        return fieldError(endInput, "End time must be after start time.");
                    }
                    AcademicModels.Semester selected = findSemester(semesterField.getValue());
                    if (selected == null) {
                        semesterField.setError("Select a valid semester.");
                        return false;
                    }

                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("course", Integer.parseInt(courseField.getValue()));
                    body.put("lecturer", Integer.parseInt(lecturerField.getValue()));
                    body.put("classroom", Integer.parseInt(classroomField.getValue()));
                    body.put("semester", selected.id);
                    body.put("academic_year", selected.academicYear);
                    body.put("day_of_week", dayField.getValue());
                    body.put("start_time", start);
                    body.put("end_time", end);
                    saveRecord(creating ? 0 : schedule.id, body);
                    return true;
                });
    }

    private void showAssignmentForm(AcademicModels.LecturerAssignment assignment) {
        boolean creating = assignment == null;
        LinearLayout form = createFormContainer();
        SelectionField lecturerField = addSelectionField(form, "Lecturer", null, false);
        SelectionField courseField = addSelectionField(form, "Course", null, false);
        SelectionField semesterField = addSelectionField(form, "Semester", null, false);
        TextInputEditText yearInput = addTextField(form, "Academic year",
                "Filled automatically from the selected semester.", InputType.TYPE_CLASS_TEXT, true);
        yearInput.setFocusable(false);
        SelectionField statusField = addSelectionField(form, "Assignment status", null, false);

        lecturerField.setChoices(lecturerChoices(), creating ? "" : integerValue(assignment.lecturer));
        courseField.setChoices(courseChoices(), creating ? "" : integerValue(assignment.course));
        semesterField.setChoices(semesterChoices(), creating ? "" : integerValue(assignment.semester));
        statusField.setChoices(Arrays.asList(
                new Choice("Assigned", "ASSIGNED"), new Choice("Removed", "REMOVED")),
                creating ? "ASSIGNED" : value(assignment.status));
        semesterField.setOnSelectionChanged(value -> {
            AcademicModels.Semester selected = findSemester(value);
            yearInput.setText(selected == null ? "" : value(selected.academicYear));
        });

        if (!creating) yearInput.setText(value(assignment.academicYear));
        showFormDialog(creating ? "Assign lecturer to course" : "Edit lecturer assignment",
                form, creating ? "Assign" : "Save", () -> {
                    SelectionField[] required = {lecturerField, courseField, semesterField, statusField};
                    for (SelectionField field : required) {
                        if (!field.hasSelection()) {
                            field.setError("Choose an option from the list.");
                            return false;
                        }
                    }
                    AcademicModels.Semester selected = findSemester(semesterField.getValue());
                    if (selected == null) {
                        semesterField.setError("Select a valid semester.");
                        return false;
                    }

                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("lecturer", Integer.parseInt(lecturerField.getValue()));
                    body.put("course", Integer.parseInt(courseField.getValue()));
                    body.put("semester", selected.id);
                    body.put("academic_year", selected.academicYear);
                    body.put("status", statusField.getValue());
                    saveRecord(creating ? 0 : assignment.id, body);
                    return true;
                });
    }

    private LinearLayout createFormContainer() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        return form;
    }

    private SelectionField addSelectionField(LinearLayout parent, String label,
                                             String helper, boolean optional) {
        return new SelectionField(parent, label, helper, optional);
    }

    private TextInputEditText addTextField(LinearLayout parent, String hint, String helper,
                                          int inputType, boolean singleLine) {
        TextInputLayout field = new TextInputLayout(this);
        field.setHint(hint);
        if (helper != null) field.setHelperText(helper);
        TextInputEditText input = new TextInputEditText(field.getContext());
        input.setInputType(inputType);
        input.setSingleLine(singleLine);
        field.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(field, formFieldParams());
        return input;
    }

    private TextInputEditText addTimeField(LinearLayout parent, String label, String initialTime) {
        TextInputLayout field = new TextInputLayout(this);
        field.setHint(label);
        field.setHelperText("Tap to choose a time.");
        TextInputEditText input = new TextInputEditText(field.getContext());
        input.setFocusable(false);
        input.setClickable(true);
        input.setInputType(InputType.TYPE_NULL);
        if (hasText(initialTime)) input.setText(formatTime(initialTime));
        input.setOnClickListener(view -> showTimePicker(input));
        field.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(field, formFieldParams());
        return input;
    }

    private void showTimePicker(TextInputEditText input) {
        int hour = 8;
        int minute = 0;
        String current = text(input);
        if (current.length() >= 5) {
            try {
                hour = Integer.parseInt(current.substring(0, 2));
                minute = Integer.parseInt(current.substring(3, 5));
            } catch (NumberFormatException ignored) {
                hour = 8;
                minute = 0;
            }
        }
        new TimePickerDialog(this, (picker, selectedHour, selectedMinute) ->
                input.setText(String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute)),
                hour, minute, true).show();
    }

    private LinearLayout.LayoutParams formFieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        return params;
    }

    private List<Choice> departmentChoices() {
        List<Choice> choices = new ArrayList<>();
        for (AcademicModels.Department department : departments) {
            choices.add(new Choice(department.code + " — " + department.name,
                    String.valueOf(department.id)));
        }
        return choices;
    }

    private List<Choice> programChoices(String departmentId) {
        List<Choice> choices = new ArrayList<>();
        for (AcademicModels.Program program : programs) {
            if (hasText(departmentId) && !departmentId.equals(String.valueOf(program.department))) {
                continue;
            }
            choices.add(new Choice(program.code + " — " + program.name,
                    String.valueOf(program.id)));
        }
        return choices;
    }

    private List<Choice> courseChoices() {
        List<Choice> choices = new ArrayList<>();
        for (AcademicModels.Course course : courses) {
            String label = value(course.code) + " — " + value(course.title);
            if ("INACTIVE".equalsIgnoreCase(course.status)) label += " (inactive)";
            choices.add(new Choice(label, String.valueOf(course.id)));
        }
        return choices;
    }

    private List<Choice> roomTypeChoices() {
        return Arrays.asList(
                new Choice("Lecture Hall", "LECTURE"),
                new Choice("Laboratory", "LAB"),
                new Choice("Seminar Room", "SEMINAR"),
                new Choice("Studio", "STUDIO"));
    }

    private String roomTypeLabel(String roomType) {
        if ("LECTURE".equalsIgnoreCase(roomType)) return "Lecture Hall";
        if ("LAB".equalsIgnoreCase(roomType)) return "Laboratory";
        if ("SEMINAR".equalsIgnoreCase(roomType)) return "Seminar Room";
        if ("STUDIO".equalsIgnoreCase(roomType)) return "Studio";
        return capitalize(value(roomType));
    }

    private List<Choice> lecturerChoices() {
        List<Choice> choices = new ArrayList<>();
        for (User lecturer : lecturers) {
            User.LecturerProfileData profile = lecturer.getLecturerProfile();
            String label = lecturer.getFullName() + "  ·  " + value(profile.getStaffId());
            if (!lecturer.isActive()) label += " (inactive account)";
            choices.add(new Choice(label, String.valueOf(profile.getProfileId())));
        }
        return choices;
    }

    private List<Choice> classroomChoices() {
        List<Choice> choices = new ArrayList<>();
        for (AcademicModels.Classroom classroom : classrooms) {
            String label = value(classroom.building) + " — " + value(classroom.name);
            if (!classroom.isAvailable) label += " (unavailable)";
            choices.add(new Choice(label, String.valueOf(classroom.id)));
        }
        return choices;
    }

    private List<Choice> semesterChoices() {
        List<Choice> choices = new ArrayList<>();
        for (AcademicModels.Semester semester : semesters) {
            choices.add(new Choice(value(semester.name) + " — " + value(semester.academicYear)
                    + " · " + capitalize(value(semester.status)), String.valueOf(semester.id)));
        }
        return choices;
    }

    private List<Choice> dayChoices() {
        List<Choice> choices = new ArrayList<>();
        for (int i = 0; i < DAY_LABELS.length; i++) {
            choices.add(new Choice(DAY_LABELS[i], DAY_VALUES[i]));
        }
        return choices;
    }

    private AcademicModels.Semester findSemester(String id) {
        if (!hasText(id)) return null;
        for (AcademicModels.Semester semester : semesters) {
            if (String.valueOf(semester.id).equals(id)) return semester;
        }
        return null;
    }

    private void putOptionalRelationship(Map<String, Object> body, String key,
                                         String value, boolean creating) {
        if (hasText(value)) {
            body.put(key, Integer.parseInt(value));
        } else if (!creating) {
            body.put(key, JsonNull.INSTANCE);
        }
    }

    private void showFormDialog(String title, LinearLayout form, String saveLabel,
                                FormAction action) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(saveLabel, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    if (action.save()) dialog.dismiss();
                }));
        dialog.show();
    }

    private void saveRecord(int id, Map<String, Object> body) {
        if (submitting) return;
        String accessToken = tokenManager.getAccessToken();
        if (accessToken == null) {
            AuthHelper.logout(this, tokenManager);
            return;
        }
        submitting = true;
        progress.setVisibility(View.VISIBLE);
        String authorization = "Bearer " + accessToken;
        if (module == Module.COURSE) {
            saveCall = id == 0
                    ? RetrofitClient.getApiService(this).createCourse(authorization, body)
                    : RetrofitClient.getApiService(this).patchCourse(authorization, id, body);
        } else if (module == Module.CLASSROOM) {
            saveCall = id == 0
                    ? RetrofitClient.getApiService(this).createClassroom(authorization, body)
                    : RetrofitClient.getApiService(this).patchClassroom(authorization, id, body);
        } else if (module == Module.SCHEDULE) {
            saveCall = id == 0
                    ? RetrofitClient.getApiService(this).createSchedule(authorization, body)
                    : RetrofitClient.getApiService(this).patchSchedule(authorization, id, body);
        } else {
            saveCall = id == 0
                    ? RetrofitClient.getApiService(this).createAssignment(authorization, body)
                    : RetrofitClient.getApiService(this).patchAssignment(authorization, id, body);
        }
        saveCall.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                                   Response<Map<String, Object>> response) {
                if (isFinishing()) return;
                submitting = false;
                progress.setVisibility(View.GONE);
                if (response.code() == 401 || response.code() == 403) {
                    AuthHelper.logout(AdminAcademicModuleActivity.this, tokenManager);
                    return;
                }
                if (!response.isSuccessful()) {
                    showMessage("Unable to save record: " + responseError(response));
                    return;
                }
                showMessage(id == 0 ? "Record created." : "Record updated.");
                loadRecords();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                if (call.isCanceled()) return;
                submitting = false;
                progress.setVisibility(View.GONE);
                showMessage("Network error while saving: " + error.getMessage());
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
        renderRecords();
    }

    private String moduleTitle() {
        if (module == Module.COURSE) return "Courses";
        if (module == Module.CLASSROOM) return "Classrooms";
        if (module == Module.SCHEDULE) return "Schedules";
        return "Assignments";
    }

    private String singularModuleName() {
        if (module == Module.COURSE) return "course";
        if (module == Module.CLASSROOM) return "classroom";
        if (module == Module.SCHEDULE) return "class schedule";
        return "lecturer assignment";
    }

    private String dayLabel(String value) {
        for (int i = 0; i < DAY_VALUES.length; i++) {
            if (DAY_VALUES[i].equalsIgnoreCase(value(value))) return DAY_LABELS[i];
        }
        return value(value);
    }

    private String combineDetails(String... parts) {
        StringBuilder details = new StringBuilder();
        for (String part : parts) {
            if (!hasText(part)) continue;
            if (details.length() > 0) details.append("  ·  ");
            details.append(part.trim());
        }
        return details.toString();
    }

    private String formatTime(String value) {
        if (!hasText(value)) return "—";
        String trimmed = value.trim();
        return trimmed.length() >= 5 ? trimmed.substring(0, 5) : trimmed;
    }

    private String integerValue(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private boolean fieldError(EditText input, String message) {
        input.setError(message);
        input.requestFocus();
        return false;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String value(String value) {
        return value == null ? "" : value;
    }

    private String capitalize(String value) {
        if (!hasText(value)) return value;
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.substring(0, 1).toUpperCase(Locale.ROOT) + lower.substring(1);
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
        if (deleteCall != null) deleteCall.cancel();
        for (Call<?> call : optionCalls) call.cancel();
        super.onDestroy();
    }

    private interface FormAction {
        boolean save();
    }

    private final class SelectionField {
        private final TextInputLayout layout;
        private final MaterialAutoCompleteTextView input;
        private final boolean optional;
        private final Map<String, String> valuesByLabel = new LinkedHashMap<>();
        private String selectedValue = "";
        private Consumer<String> selectionListener;

        SelectionField(LinearLayout parent, String hint, String helper, boolean optional) {
            this.optional = optional;
            layout = new TextInputLayout(AdminAcademicModuleActivity.this);
            layout.setHint(hint);
            if (helper != null) layout.setHelperText(helper);
            layout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
            input = new MaterialAutoCompleteTextView(layout.getContext());
            input.setKeyListener(null);
            input.setInputType(InputType.TYPE_NULL);
            input.setThreshold(0);
            input.setOnClickListener(view -> input.showDropDown());
            input.setOnItemClickListener((adapter, view, position, itemId) -> {
                String label = String.valueOf(adapter.getItemAtPosition(position));
                selectedValue = valuesByLabel.get(label);
                layout.setError(null);
                if (selectionListener != null) selectionListener.accept(selectedValue);
            });
            layout.addView(input, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            parent.addView(layout, formFieldParams());
        }

        void setChoices(List<Choice> choices, String value) {
            valuesByLabel.clear();
            if (optional) valuesByLabel.put("No selection", "");
            for (Choice choice : choices) valuesByLabel.put(choice.label, choice.value);
            input.setAdapter(new ArrayAdapter<>(
                    AdminAcademicModuleActivity.this,
                    android.R.layout.simple_list_item_1,
                    new ArrayList<>(valuesByLabel.keySet())));
            setValue(value);
        }

        void setValue(String value) {
            String target = value == null ? "" : value;
            for (Map.Entry<String, String> option : valuesByLabel.entrySet()) {
                if (target.equals(option.getValue())) {
                    selectedValue = target;
                    input.setText(option.getKey(), false);
                    layout.setError(null);
                    return;
                }
            }
            if (optional) {
                selectedValue = "";
                input.setText("No selection", false);
            } else {
                selectedValue = "";
                input.setText("", false);
            }
        }

        String getValue() {
            return selectedValue;
        }

        boolean hasSelection() {
            return optional || hasText(selectedValue);
        }

        void setError(String message) {
            layout.setError(message);
        }

        void setOnSelectionChanged(Consumer<String> listener) {
            selectionListener = listener;
        }
    }
}
