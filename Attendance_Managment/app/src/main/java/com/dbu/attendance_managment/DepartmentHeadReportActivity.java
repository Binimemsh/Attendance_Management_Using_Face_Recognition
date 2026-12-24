package com.dbu.attendance_managment;

import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dbu.attendance_managment.api.ApiService;
import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DepartmentHeadReportActivity extends AppCompatActivity {
    private ApiService api;
    private String token;
    private ProgressBar progress;
    private TextView error;
    private TextView content;
    private TextView generated;
    private TextInputEditText startDate;
    private TextInputEditText endDate;
    private AutoCompleteTextView programView;
    private AutoCompleteTextView courseView;
    private final Map<String, String> programs = new LinkedHashMap<>();
    private final Map<String, String> courses = new LinkedHashMap<>();
    private Map<String, Object> reportData;
    private String reportText = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_department_head_report);
        api = RetrofitClient.getApiService(this);
        token = "Bearer " + new TokenManager(this).getAccessToken();
        progress = findViewById(R.id.pbReport);
        error = findViewById(R.id.tvReportError);
        content = findViewById(R.id.tvReportContent);
        generated = findViewById(R.id.tvReportGenerated);
        startDate = findViewById(R.id.etReportStart);
        endDate = findViewById(R.id.etReportEnd);
        programView = findViewById(R.id.actReportProgram);
        courseView = findViewById(R.id.actReportCourse);
        startDate.setOnClickListener(v -> chooseDate(startDate));
        endDate.setOnClickListener(v -> chooseDate(endDate));
        findViewById(R.id.btnReportBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnReportApply).setOnClickListener(v -> loadReport());
        findViewById(R.id.btnReportCsv).setOnClickListener(v -> exportCsv());
        findViewById(R.id.btnReportPdf).setOnClickListener(v -> exportPdf());
        loadOptions();
        loadReport();
    }

    private void loadOptions() {
        api.getDepartmentHeadOptions(token).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    showError("Could not load report filter options.");
                    return;
                }
                bindOptions(programView, programs, response.body().get("programs"),
                        item -> item.get("code") + " - " + item.get("name"), "All programs");
                bindOptions(courseView, courses, response.body().get("courses"),
                        item -> item.get("code") + " - " + item.get("title"), "All courses");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                showError("Network error while loading report filters.");
            }
        });
    }

    private interface LabelMaker {
        String label(Map<String, Object> item);
    }

    private void bindOptions(AutoCompleteTextView view, Map<String, String> ids, Object raw,
                             LabelMaker labelMaker, String allLabel) {
        List<String> labels = new ArrayList<>();
        labels.add(allLabel);
        ids.put(allLabel, "");
        if (raw instanceof List) {
            for (Object value : (List<?>) raw) {
                if (!(value instanceof Map)) continue;
                Map<String, Object> item = (Map<String, Object>) value;
                String label = labelMaker.label(item);
                labels.add(label);
                ids.put(label, String.valueOf(item.get("id")));
            }
        }
        view.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        view.setText(allLabel, false);
    }

    private void chooseDate(TextInputEditText target) {
        java.util.Calendar today = java.util.Calendar.getInstance();
        new DatePickerDialog(this, (picker, year, month, day) ->
                target.setText(String.format(java.util.Locale.US, "%04d-%02d-%02d",
                        year, month + 1, day)),
                today.get(java.util.Calendar.YEAR), today.get(java.util.Calendar.MONTH),
                today.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void loadReport() {
        String start = value(startDate);
        String end = value(endDate);
        if (!start.isEmpty() && !end.isEmpty() && start.compareTo(end) > 0) {
            showError("Start date must not be after end date.");
            return;
        }
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        api.getDepartmentHeadReports(token, start, end,
                selectedId(programView, programs), selectedId(courseView, courses), "")
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            showError("Unable to load department reports.");
                            return;
                        }
                        reportData = response.body();
                        reportText = formatReport(reportData);
                        content.setText(reportText);
                        generated.setText("Generated: " + display(reportData.get("generated_at"))
                                + " | Filters: " + filterDescription());
                        Object rawCourses = reportData.get("courses");
                        ((DepartmentHeadReportChartView) findViewById(R.id.reportAttendanceChart))
                                .setCourses(rawCourses instanceof List
                                        ? (List<Map<String, Object>>) rawCourses : null);
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        showError("Network error while loading reports.");
                    }
                });
    }

    private String formatReport(Map<String, Object> data) {
        StringBuilder text = new StringBuilder();
        text.append("Enrollment summary\nStudents: ")
                .append(display(data.get("student_enrollment_count"))).append('\n');
        appendItems(text, "Enrollment by program", data.get("enrollment_by_program"),
                item -> item.get("name") + ": " + item.get("enrollment_count") + " students");
        text.append("\nLecturer workload\nAssignments: ")
                .append(display(data.get("lecturer_assignment_count"))).append('\n');
        appendItems(text, "Lecturer workload", data.get("lecturer_workload"),
                item -> item.get("lecturer") + ": " + item.get("assigned_courses") + " courses");
        appendItems(text, "Course distribution", data.get("course_distribution"),
                item -> item.get("program") + ": " + item.get("course_count") + " courses");
        Map<String, Object> attendance = map(data.get("attendance_summary"));
        Map<String, Object> counts = map(attendance.get("counts"));
        text.append("\nAttendance summary\nPresent: ").append(display(counts.get("PRESENT")))
                .append(" | Absent: ").append(display(counts.get("ABSENT")))
                .append(" | Late: ").append(display(counts.get("LATE")))
                .append(" | Excused: ").append(display(counts.get("EXCUSED")))
                .append("\nOverall attendance: ")
                .append(display(attendance.get("attendance_percentage"))).append("%\n");
        appendItems(text, "Student attendance", data.get("student_attendance"),
                item -> item.get("student_id") + " " + item.get("student")
                        + ": " + display(item.get("attendance_percentage")) + "% ("
                        + item.get("attended_sessions") + "/" + item.get("eligible_sessions") + ")");
        appendItems(text, "Low-attendance courses (<75%)", data.get("low_attendance_courses"),
                item -> item.get("course_code") + " " + item.get("course_title") + ": "
                        + display(item.get("attendance_percentage")) + "%");
        return text.toString();
    }

    private interface ItemFormatter {
        String format(Map<String, Object> item);
    }

    private void appendItems(StringBuilder text, String heading, Object raw, ItemFormatter formatter) {
        text.append('\n').append(heading).append('\n');
        if (!(raw instanceof List) || ((List<?>) raw).isEmpty()) {
            text.append("No data for this report period.\n");
            return;
        }
        for (Object value : (List<?>) raw) {
            if (value instanceof Map) text.append("- ").append(formatter.format((Map<String, Object>) value)).append('\n');
        }
    }

    private void exportCsv() {
        if (reportData == null) {
            showError("Load a report before exporting.");
            return;
        }
        setExportButtonsEnabled(false);
        api.exportDepartmentHeadReportCsv(token, "csv", value(startDate), value(endDate),
                selectedId(programView, programs), selectedId(courseView, courses), "")
                .enqueue(new Callback<ResponseBody>() {
                    @Override
                    public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                        setExportButtonsEnabled(true);
                        if (!response.isSuccessful() || response.body() == null) {
                            showError("CSV export failed.");
                            return;
                        }
                        try (ResponseBody body = response.body()) {
                            Uri uri = saveFile("department-attendance-report.csv", "text/csv",
                                    body.byteStream());
                            if (uri == null) showError("Could not save the CSV report.");
                            else Toast.makeText(DepartmentHeadReportActivity.this,
                                    "CSV saved to Downloads/AttendanceReports.", Toast.LENGTH_LONG).show();
                        } catch (IOException ex) {
                            showError("Could not save the CSV report: " + ex.getMessage());
                        }
                    }

                    @Override
                    public void onFailure(Call<ResponseBody> call, Throwable t) {
                        setExportButtonsEnabled(true);
                        showError("Network error while exporting CSV.");
                    }
                });
    }

    private void exportPdf() {
        if (reportData == null) {
            showError("Load a report before exporting.");
            return;
        }
        android.graphics.pdf.PdfDocument document = new android.graphics.pdf.PdfDocument();
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(10);
        int pageNumber = 1;
        int y = 44;
        android.graphics.pdf.PdfDocument.Page page = document.startPage(
                new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNumber).create());
        android.graphics.Canvas canvas = page.getCanvas();
        paint.setTextSize(16);
        paint.setFakeBoldText(true);
        canvas.drawText("Department Attendance Report", 40, y, paint);
        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        y += 20;
        String pdfText = "Department: " + reportData.get("department") + "\n"
                + "Generated: " + reportData.get("generated_at") + "\n"
                + "Filters: " + filterDescription() + "\n\n" + reportText;
        for (String line : wrap(pdfText, 95)) {
            if (y > 805) {
                document.finishPage(page);
                pageNumber++;
                page = document.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(
                        595, 842, pageNumber).create());
                canvas = page.getCanvas();
                y = 40;
            }
            canvas.drawText(line, 40, y, paint);
            y += 15;
        }
        document.finishPage(page);
        try {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            document.writeTo(bytes);
            Uri uri = saveBytes("department-attendance-report.pdf", "application/pdf", bytes.toByteArray());
            if (uri == null) showError("Could not save the PDF report.");
            else Toast.makeText(this, "PDF saved to Downloads/AttendanceReports.", Toast.LENGTH_LONG).show();
        } catch (IOException ex) {
            showError("Could not create the PDF report: " + ex.getMessage());
        } finally {
            document.close();
        }
    }

    private List<String> wrap(String text, int maxLength) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\\n")) {
            while (paragraph.length() > maxLength) {
                int split = paragraph.lastIndexOf(' ', maxLength);
                if (split <= 0) split = maxLength;
                lines.add(paragraph.substring(0, split));
                paragraph = paragraph.substring(split).trim();
            }
            lines.add(paragraph);
        }
        return lines;
    }

    private Uri saveFile(String name, String mimeType, java.io.InputStream input) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
            values.put(MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/AttendanceReports");
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return null;
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new IOException("Unable to open the report file.");
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            } catch (IOException exception) {
                getContentResolver().delete(uri, null, null);
                throw exception;
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, ready, null, null);
            return uri;
        }
        File downloads = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (downloads == null) throw new IOException("App downloads storage is unavailable.");
        File directory = new File(downloads, "AttendanceReports");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Unable to create report folder.");
        File file = new File(directory, name);
        try (OutputStream output = new FileOutputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
        }
        return Uri.fromFile(file);
    }

    private Uri saveBytes(String name, String mimeType, byte[] bytes) throws IOException {
        return saveFile(name, mimeType, new java.io.ByteArrayInputStream(bytes));
    }

    private void setExportButtonsEnabled(boolean enabled) {
        findViewById(R.id.btnReportCsv).setEnabled(enabled);
        findViewById(R.id.btnReportPdf).setEnabled(enabled);
    }

    private String selectedId(AutoCompleteTextView view, Map<String, String> options) {
        String label = view.getText() == null ? "" : view.getText().toString();
        return options.getOrDefault(label, "");
    }

    private String filterDescription() {
        return "start=" + value(startDate) + ", end=" + value(endDate)
                + ", program=" + selectedLabel(programView, "All programs")
                + ", course=" + selectedLabel(courseView, "All courses");
    }

    private String selectedLabel(AutoCompleteTextView view, String fallback) {
        String label = view.getText() == null ? "" : view.getText().toString().trim();
        return label.isEmpty() ? fallback : label;
    }

    private String value(TextInputEditText view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }

    private String display(Object value) {
        return value == null ? "N/A" : String.valueOf(value);
    }

    private Map<String, Object> map(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : new LinkedHashMap<>();
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }
}
