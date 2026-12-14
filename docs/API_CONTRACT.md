# Attendance Management System - OpenAPI & REST API Contract

## Base URL
- Development Emulator: `http://10.0.2.2:8000/api/v1/`
- Local Device / Testing: `http://<HOST_IP>:8000/api/v1/`
- Production: `https://<DOMAIN>/api/v1/`

---

## 1. Authentication (`/api/v1/auth/`)
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| POST | `/api/v1/auth/login/` | Primary login via `university_id` & `password` | No |
| POST | `/api/v1/auth/refresh/` | Refresh JWT access token | No |
| POST | `/api/v1/auth/logout/` | Blacklist refresh token & revoke session | Yes |
| POST | `/api/v1/auth/change-password/` | Update authenticated user password | Yes |
| POST | `/api/v1/auth/password-reset/request/` | Request recovery token | No |
| POST | `/api/v1/auth/password-reset/confirm/` | Complete recovery with token | No |
| GET | `/api/v1/auth/me/` | Fetch current user & profile | Yes |
| GET | `/api/v1/auth/biometric-policy/` | Fetch institutional biometric policy | Yes |
| POST | `/api/v1/auth/provision/` | Provision accounts (Admin only) | Admin |

---

## 2. Administrator Management (`/api/v1/admin/`)
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| GET/POST | `/api/v1/admin/users/` | Search/filter and provision accounts. Filters: `role`, `department`, `program`, `is_active`, `search` | Admin |
| GET/PATCH | `/api/v1/admin/users/{id}/` | Retrieve/update permitted profile fields | Admin |
| POST | `/api/v1/admin/users/{id}/activate/` | Activate account | Admin |
| POST | `/api/v1/admin/users/{id}/deactivate/` | Deactivate account and revoke sessions | Admin |
| POST | `/api/v1/admin/users/{id}/reset-password/` | Generate temporary password and require change | Admin |
| GET | `/api/v1/admin/dashboard/stats/` | Real database dashboard statistics and recent audit records | Admin |

Account provisioning accepts `STUDENT`, `LECTURER`, `DEPARTMENT_HEAD`, and `ADMIN`.
Department Head provisioning requires a valid `department_id`. Department reassignment is
restricted to authorized Administrators; Department Head accounts never receive
Administrator permissions.

### Academic APIs (`/api/v1/academics/`)
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| CRUD | `/departments/` | Department records | Admin |
| CRUD | `/programs/` | Program records; filter by `department` | Admin |
| CRUD | `/semesters/` | Semester records | Admin |
| CRUD | `/courses/` | Course records; filter by `department`, `program`, `status` | Admin |
| CRUD | `/classrooms/` | Classroom records | Admin |
| CRUD | `/schedules/` | Timetable records with lecturer/classroom/course conflict validation | Admin |
| CRUD | `/enrollments/` | Student course enrollment with duplicate prevention | Admin |
| CRUD | `/assignments/` | Lecturer course assignment with duplicate prevention | Admin |

### Audit API
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| GET | `/api/v1/audit/logs/` | Read-only search/filter audit trail | Admin |

---

## 3. Lecturer Module (`/api/v1/lecturer/`)
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| GET | `/api/v1/lecturer/courses/` | List assigned courses | Lecturer |
| GET | `/api/v1/lecturer/courses/{id}/students/` | List enrolled students | Lecturer |
| GET | `/api/v1/lecturer/timetable/` | View lecturer schedule | Lecturer |
| POST | `/api/v1/lecturer/sessions/` | Create attendance session | Lecturer |
| POST | `/api/v1/lecturer/sessions/{id}/photos/` | Upload multiple classroom photos | Lecturer |
| GET | `/api/v1/lecturer/sessions/{id}/recognition-job/` | Check status of face recognition job | Lecturer |
| GET | `/api/v1/lecturer/sessions/{id}/proposals/` | Review proposed attendance matches | Lecturer |
| POST | `/api/v1/lecturer/sessions/{id}/corrections/` | Correct/adjust match proposals | Lecturer |
| POST | `/api/v1/lecturer/sessions/{id}/confirm/` | Confirm official attendance records | Lecturer |
| GET | `/api/v1/lecturer/reports/` | Attendance analytics & reports | Lecturer |

---

## 4. Student Module (`/api/v1/student/`)
| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| GET | `/api/v1/student/profile/` | View student details & department | Student |
| GET | `/api/v1/student/courses/` | View enrolled courses & attendance % | Student |
| GET | `/api/v1/student/timetable/` | Weekly schedule | Student |
| GET | `/api/v1/student/attendance/` | Historical attendance log | Student |
| POST | `/api/v1/student/disputes/` | File an attendance dispute | Student |
| GET | `/api/v1/student/planner/tasks/` | Personal academic tasks | Student |
| GET | `/api/v1/student/planner/events/` | Academic calendar & deadlines | Student |
| GET/PUT | `/api/v1/student/reminder-preferences/` | Configure reminder timing | Student |
