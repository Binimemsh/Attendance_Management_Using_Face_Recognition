# Department Head Module

## Architecture

Department Head access is scoped from `DepartmentHeadProfile.department`. The client is never
trusted for department ownership. Backend views resolve the authenticated user's department and
filter or validate every student, lecturer, course, program, schedule, assignment, attendance,
report, and audit query against it.

## Backend endpoints

| Endpoint | Operations |
|---|---|
| `/api/v1/department-head/dashboard/` | Dashboard statistics and recent activity |
| `/api/v1/department-head/department/` | Department profile |
| `/api/v1/department-head/options/` | Authenticated, department-scoped course/program/lecturer choices plus available rooms and semesters |
| `/api/v1/department-head/students/` | Paginated/filtered student list and creation |
| `/api/v1/department-head/students/{id}/` | Student detail, update, and status change |
| `/api/v1/department-head/lecturers/` | Paginated/filtered lecturer list and creation |
| `/api/v1/department-head/lecturers/{id}/` | Lecturer detail and update |
| `/api/v1/department-head/programs/` | Paginated/filtered program list and creation |
| `/api/v1/department-head/programs/{id}/` | Program detail and update |
| `/api/v1/department-head/courses/` | Paginated/filtered course list and creation |
| `/api/v1/department-head/courses/{id}/` | Course detail and update |
| `/api/v1/department-head/assignments/` | Lecturer-course assignments |
| `/api/v1/department-head/assignments/{id}/` | Remove assignment |
| `/api/v1/department-head/schedules/` | Schedule list and creation |
| `/api/v1/department-head/schedules/{id}/` | Schedule update and deletion |
| `/api/v1/department-head/attendance/` | Department attendance records; date, start/end, program, course, lecturer, and status filters |
| `/api/v1/department-head/attendance/sessions/` | Paginated attendance sessions; date range, program, course, lecturer, and status filters with session totals |
| `/api/v1/department-head/attendance/sessions/{id}/` | Read-only attendance session detail |
| `/api/v1/department-head/reports/` | Enrollment, workload, course, attendance, student-attendance, and low-attendance summaries |
| `/api/v1/department-head/reports/?format=csv` | Filtered attendance CSV export |
| `/api/v1/department-head/activity/` | Department audit activity |

## Pagination

Student, lecturer, course, program, assignment, and activity endpoints return paginated
`count`, `page`, `page_size`, and `results` when `page` or `page_size` is supplied. Existing
list requests remain backward-compatible when no pagination parameters are supplied.

## Student and lecturer accounts

Department Head student and lecturer creation reuses `UserProvisionSerializer`, generated
usernames, secure temporary passwords, role validation, and Django password hashing.
Temporary passwords are returned only by the creation response. Department Heads cannot change
roles or create Administrators. User patch operations cannot change university identity or role.

## Department isolation

All object lookups include the authenticated Department Head's department. Cross-department
student, lecturer, course, program, schedule, assignment, and attendance IDs return `404`.
Lecturer assignment and schedule creation validates department ownership and existing academic
relationships.

## Android

The Department Head dashboard provides live statistics, refresh, loading/error states, and
navigation to [DepartmentHeadManagementActivity.java](../Attendance_Managment/app/src/main/java/com/dbu/attendance_managment/DepartmentHeadManagementActivity.java).
The management screen provides searchable sections for students, lecturers, courses, programs,
schedules, attendance, and activity.

## Existing role-test coverage

Department Head role tests cover dashboard isolation, cross-department student denial,
cross-department course and assignment denial, student pagination, course CRUD, and
lecturer/attendance boundaries.

## Android implementation

Dedicated Department Head Android activities now include:

- `DepartmentHeadDashboardActivity`
- `DepartmentHeadStudentListActivity` and `DepartmentHeadStudentFormActivity`
- `DepartmentHeadLecturerListActivity` and `DepartmentHeadLecturerFormActivity`
- `DepartmentHeadProgramListActivity` and `DepartmentHeadProgramFormActivity`
- `DepartmentHeadCourseListActivity` and `DepartmentHeadCourseFormActivity`
- `DepartmentHeadScheduleListActivity` and `DepartmentHeadScheduleFormActivity`
- `DepartmentHeadTimetableActivity` for daily and weekly views
- `DepartmentHeadAssignmentListActivity`
- `DepartmentHeadAttendanceListActivity` and `DepartmentHeadAttendanceDetailActivity`
- `DepartmentHeadReportActivity`
- `DepartmentHeadActivityListActivity`
- `DepartmentHeadProfileActivity`

The schedule form uses backend-provided course, program, lecturer, room, and semester choices,
day selection, and time pickers. It checks that end time is later than start time; the backend
checks lecturer assignment, department scope, course schedule overlap, lecturer conflicts, and
classroom conflicts and returns validation errors to the form.

The attendance screen provides start/end date pickers and program, course, lecturer, and status
filters backed by the paginated Department Head session endpoint. Each row displays present,
absent, late, excused, and attendance-percentage totals. Session details show the read-only
student breakdown. Department Head attendance endpoints expose no write methods.

Reports include enrollment by program, lecturer workload, course distribution, attendance
status and percentage, student attendance, and courses below 75%. The report screen includes
date/program/course filters, a lightweight course-attendance bar chart, and real-data CSV and
PDF exports. CSV is generated by the backend with a title, generation timestamp, active filters,
and column headings. PDF is generated on Android from the loaded report data with the same
metadata. On Android 10 and newer, files are saved in `Downloads/AttendanceReports` using
MediaStore; older supported Android versions use app-specific Downloads storage. No broad
storage permission is requested.

## Validation and security

- All new endpoints require an authenticated Department Head role.
- Department-bound data is resolved from the authenticated profile, never a client department ID.
- The options and attendance-session endpoints return only records in that Department Head's
  department; cross-department session details return `404`.
- Attendance is read-only. The Android session screen only issues GET requests.
- Schedule create/edit rejects missing choices and invalid time ranges in Android; server-side
  checks remain authoritative for department ownership, lecturer-course-semester assignment,
  and schedule conflicts.
- CSV/PDF export is enabled only after a real report response is loaded. Export requests carry
  the current date, program, and course filters.

## Verification

Final local verification for this completion pass:

- `python manage.py check`: passed; no issues.
- `python manage.py makemigrations --check --dry-run`: passed; no model changes detected.
- `python -m pytest -q`: **109 passed**.
- Android `:app:testDebugUnitTest`: passed; **27 unit tests**.
- Android `:app:assembleDebug` and `:app:assembleDebugAndroidTest`: **BUILD SUCCESSFUL**.
- Android `:app:connectedDebugAndroidTest`: could not execute because Gradle found **no
  connected devices**; instrumentation sources compiled.
- Debug APK: `Attendance_Managment/app/build/outputs/apk/debug/app-debug.apk`.

## Known limitations

- Instrumentation tests require an emulator or device and have only been compiled in this
  environment; UI behavior and MediaStore exports have not been device-executed.
- PDF report export is a text report with a charted summary in the app; the PDF does not embed
  the on-screen chart.
- The dashboard's activity previews remain separate from the detailed activity-history screen.
