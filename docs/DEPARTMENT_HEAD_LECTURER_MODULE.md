# Department Head and Lecturer Module

## Department Head endpoints
- `GET /api/v1/department-head/dashboard/`
- `GET /api/v1/department-head/department/`
- `GET|POST /api/v1/department-head/programs/`
- `GET /api/v1/department-head/students/`
- `GET /api/v1/department-head/lecturers/`
- `GET|POST /api/v1/department-head/courses/`
- `GET|POST /api/v1/department-head/schedules/`
- `GET /api/v1/department-head/attendance/`
- `GET /api/v1/department-head/reports/`

Department Head access is derived from `DepartmentHeadProfile.department`. Client-supplied department
identifiers are never used for authorization. Program and course writes are constrained to that department.
Schedule writes validate assigned lecturers and reuse existing classroom and lecturer conflict validation.

## Lecturer endpoints
- `GET /api/v1/lecturer/dashboard/`
- `GET /api/v1/lecturer/courses/`
- `GET /api/v1/lecturer/students/`
- `GET /api/v1/lecturer/schedule/`
- `GET|POST /api/v1/lecturer/assignments/`
- `GET|POST /api/v1/lecturer/examinations/`
- `GET /api/v1/lecturer/reports/`
- `GET|POST /api/v1/lecturer/attendance/sessions/`
- `POST /api/v1/lecturer/attendance/manual/`
- `POST /api/v1/lecturer/attendance/sessions/{id}/confirm/`
- `POST /api/v1/recognition/lecturer/attendance/sessions/{id}/images/`
- `GET /api/v1/recognition/lecturer/attendance/sessions/{id}/recognition/`

Lecturer access is derived from `LecturerProfile` and `LecturerAssignment`. Students are only returned
for courses assigned to the authenticated lecturer.

## Recognition adapter
`apps/recognition/services.py` defines the provider-independent `RecognitionProvider` contract.
`MockRecognitionProvider` supports tests. `PrivateApiRecognitionProvider` and
`LocalPythonRecognitionProvider` are integration points requiring the model team's delivery contract.
All providers must return `job_id`, `status`, `results`, `unrecognized_faces`, and `processing_summary`.

## Attendance confirmation
Lecturers can create sessions for assigned courses, save manual statuses, upload classroom photographs,
retrieve recognition results, and confirm records. Duplicate student/session records are prevented by
the existing database constraint. Confirmation is audited.
