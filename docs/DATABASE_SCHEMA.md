# Attendance Management System - Database Schema Specification

## 1. Relational Entity Overview
PostgreSQL is the target relational database, utilizing normalized relations, integrity constraints, and indexes.

```mermaid
erDiagram
    USER ||--o| STUDENT_PROFILE : has
    USER ||--o| LECTURER_PROFILE : has
    USER ||--o| ADMIN_PROFILE : has
    USER ||--o{ DEVICE_SESSION : authenticates
    
    DEPARTMENT ||--o{ PROGRAM : offers
    PROGRAM ||--o{ STUDENT_PROFILE : belongs
    DEPARTMENT ||--o{ LECTURER_PROFILE : belongs
    DEPARTMENT ||--o{ COURSE : hosts
    
    COURSE ||--o{ LECTURER_ASSIGNMENT : assigned
    LECTURER_PROFILE ||--o{ LECTURER_ASSIGNMENT : teaches
    
    COURSE ||--o{ ENROLLMENT : enlists
    STUDENT_PROFILE ||--o{ ENROLLMENT : attends
    
    COURSE ||--o{ CLASS_SCHEDULE : timetable
    CLASSROOM ||--o{ CLASS_SCHEDULE : hosted_at
    
    CLASS_SCHEDULE ||--o{ ATTENDANCE_SESSION : session
    ATTENDANCE_SESSION ||--o{ ATTENDANCE_PHOTO : captures
    ATTENDANCE_SESSION ||--o{ RECOGNITION_JOB : processes
    RECOGNITION_JOB ||--o{ FACE_DETECTION : identifies
    FACE_DETECTION ||--o| RECOGNITION_PROPOSAL : proposes
    ATTENDANCE_SESSION ||--o{ ATTENDANCE_RECORD : confirms
    ATTENDANCE_RECORD ||--o{ ATTENDANCE_DISPUTE : disputed
    
    STUDENT_PROFILE ||--o{ ACADEMIC_TASK : tracks
    COURSE ||--o{ ACADEMIC_EVENT : schedules
    USER ||--o{ REMINDER_PREFERENCE : configures
    USER ||--o{ AUDIT_LOG : actions
```

## 2. Core Tables and Schema Constraints

### 2.1 Accounts & Identity
- **`accounts_user`**:
  - `id`: BigAutoField, Primary Key
  - `university_id`: CharField(32), Unique, Index, Format: `^DBU[A-Za-z0-9_-]{4,20}$`
  - `username`: CharField(150), Unique
  - `email`: EmailField, Index
  - `password`: CharField(128) [Django PBKDF2]
  - `role`: CharField(10) ['ADMIN', 'LECTURER', 'STUDENT']
  - `failed_login_attempts`: IntegerField(default=0)
  - `lockout_until`: DateTimeField(null=True)
  - `must_change_password`: BooleanField(default=False)
  - `is_active`: BooleanField(default=True)
  - `created_at`, `updated_at`: DateTimeField

- **`accounts_devicesession`**:
  - `id`: UUIDField, Primary Key
  - `user_id`: ForeignKey(User, on_delete=CASCADE)
  - `device_id`: CharField(64)
  - `device_name`: CharField(128)
  - `refresh_token_jti`: CharField(64), Unique
  - `last_active`: DateTimeField
  - `is_revoked`: BooleanField(default=False)

- **`accounts_passwordresettoken`**:
  - `token`: UUIDField, Primary Key
  - `user_id`: ForeignKey(User, on_delete=CASCADE)
  - `created_at`: DateTimeField
  - `expires_at`: DateTimeField
  - `is_used`: BooleanField(default=False)

### 2.2 Academics
- **`academics_department`**: `id`, `code`, `name`
- **`academics_program`**: `id`, `code`, `name`, `department_id`
- **`academics_semester`**: `id`, `name`, `start_date`, `end_date`, `is_current`
- **`academics_course`**: `id`, `code` (Unique), `title`, `department_id`, `credits`
- **`academics_classroom`**: `id`, `building`, `room_number`, `capacity`
- **`academics_enrollment`**: `id`, `student_id`, `course_id`, `semester_id`, Unique(`student_id`, `course_id`, `semester_id`)
- **`academics_lecturerassignment`**: `id`, `lecturer_id`, `course_id`, `semester_id`, Unique(`lecturer_id`, `course_id`, `semester_id`)
- **`academics_classschedule`**: `id`, `course_id`, `classroom_id`, `day_of_week`, `start_time`, `end_time`

### 2.2.1 Phase 2 Account Relationships
- `accounts_studentprofile.department_record_id`: ForeignKey to Department (PROTECT, nullable)
- `accounts_studentprofile.program_id`: ForeignKey to Program (PROTECT, nullable)
- `accounts_lecturerprofile.department_record_id`: ForeignKey to Department (PROTECT, nullable)
- `accounts_departmentheadprofile.department_id`: ForeignKey to Department (PROTECT, required)
- `accounts_departmentheadprofile.user_id`: OneToOneField to User (CASCADE)
- `accounts_departmentheadprofile.head_id`: Unique Department Head identifier
- `accounts_studentprofile` enforces one student profile per user and unique student ID.
- `accounts_lecturerprofile` enforces one lecturer profile per user and unique staff ID.
- `academics_course` validates that an assigned program belongs to the selected department.

### 2.3 Attendance & Recognition
- **`attendance_session`**:
  - `id`: BigAutoField, Primary Key
  - `course_id`: ForeignKey(Course)
  - `lecturer_id`: ForeignKey(LecturerProfile)
  - `session_datetime`: DateTimeField
  - `is_confirmed`: BooleanField(default=False)
  - `confirmed_at`: DateTimeField(null=True)
- **`attendance_photo`**:
  - `id`: UUIDField, Primary Key
  - `session_id`: ForeignKey(AttendanceSession)
  - `image`: ImageField
  - `uploaded_at`: DateTimeField
- **`recognition_job`**:
  - `id`: UUIDField, Primary Key
  - `session_id`: ForeignKey(AttendanceSession)
  - `status`: ['QUEUED', 'PROCESSING', 'COMPLETED', 'COMPLETED_WITH_WARNINGS', 'FAILED']
  - `provider`: CharField(32) ['MOCK', 'HTTP_API', 'LOCAL_PYTHON']
  - `diagnostics`: JSONField
- **`recognition_proposal`**:
  - `id`: BigAutoField, Primary Key
  - `job_id`: ForeignKey(RecognitionJob)
  - `student_id`: ForeignKey(StudentProfile, null=True)
  - `bounding_box`: JSONField
  - `confidence_score`: FloatField(null=True)
  - `match_status`: ['MATCHED', 'UNCERTAIN', 'UNRECOGNIZED']
  - `is_accepted`: BooleanField(default=True)
- **`attendance_record`**:
  - `id`: BigAutoField, Primary Key
  - `session_id`: ForeignKey(AttendanceSession)
  - `student_id`: ForeignKey(StudentProfile)
  - `status`: ['PRESENT', 'ABSENT', 'EXCUSED', 'LATE']
  - `verification_method`: ['FACE_RECOGNITION', 'MANUAL_LECTURER', 'DISPUTE_RESOLUTION']
  - Unique Constraint: `(session_id, student_id)`

### 2.4 Phase 5 Student Models
- **`attendance_attendancerecord`**: links a `StudentProfile` to an
  `AttendanceSession` and `Course`, with status `PRESENT|ABSENT|LATE|EXCUSED`,
  recording method, confirmation flag and unique `(student_id, session_id)`.
- **`attendance_attendancedispute`**: links an attendance record and student to a
  reason, explanation, pending/review/approved/rejected status and optional reviewer/audit fields.
- **`academics_personalplannertask`**: student-owned title, description, category,
  due date/time, priority, completion status and reminder settings.
- **`academics_assignment`**: course/semester assignment metadata and deadline.
- **`academics_examination`**: course/semester quiz, midterm, final or practical schedule.
- **`accounts_studentnotification`**: student-owned notification title, description,
  category, read status and optional navigation/entity metadata.
