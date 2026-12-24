# Face Recognition Attendance Management System

A secure, maintainable, full-stack Attendance Management System developed for university environments, featuring a native Java Android application, Django REST Framework backend, replaceable face-recognition adapter, and multi-role academic dashboards.

---

## 1. Architecture & Technology Stack

### Android Mobile Client (`Attendance_Managment/`)
- **Language**: Java 17 (Android Studio Gradle build). Zero Kotlin in application code.
- **Minimum SDK**: API 26 (Android 8.0) | **Target SDK**: API 34 (Android 14)
- **Biometric Security**: AndroidX Biometric (`BIOMETRIC_STRONG`) supporting hardware fingerprint and face unlock.
- **Secure Token Storage**: Android Keystore AES-256 GCM encrypted preferences (`EncryptedSharedPreferences`).
- **Networking**: Retrofit 2 + OkHttp 3 with JWT token authentication & automatic session handling.
- **UI Components**: Google Material Components 3 (Material Design 3).

### Backend System (`attendance-backend/`)
- **Framework**: Python 3.15 + Django 5.0 + Django REST Framework 3.15.
- **Authentication**: JWT authentication with SimpleJWT, token blacklisting, and device session auditing.
- **Security**: Custom password policy (min 12 chars, upper, lower, digit, special symbol), 5-attempt brute-force lockout, and generic error messaging.
- **Database**: PostgreSQL (production) / SQLite (development & testing).
- **Face Recognition Layer**: Replaceable adapter interface supporting Mock Provider, Private HTTP API, and Local Python Inference.

---

## 2. Repository Structure

```
AndroidStudioProjects/
├── docs/                                # Technical Specifications & Integration Contracts
│   ├── API_CONTRACT.md                  # OpenAPI specification and endpoint reference
│   ├── AUTHENTICATION.md                # Identity, lockout & biometric security policies
│   ├── DATABASE_SCHEMA.md               # Normalized relational schema & constraints
│   ├── RECOGNITION_INTEGRATION.md       # Face recognition adapter contract & schemas
│   ├── ANDROID_SETUP.md                 # Android architecture and setup guide
│   └── TESTING.md                       # Test suites and execution protocols
├── attendance-backend/                  # Django REST Framework Backend
│   ├── apps/
│   │   ├── accounts/                    # Users, DBU University ID validation, auth endpoints
│   │   ├── academics/                   # Departments, courses, enrollments, schedules
│   │   ├── attendance/                  # Attendance sessions, photos, official records
│   │   └── recognition/                 # Recognition adapter layer & jobs
│   ├── config/                          # Django settings and root routing
│   └── manage.py
├── Attendance_Managment/                # Native Java Android Application
│   ├── app/src/main/java/com/dbu/attendance_managment/
│   │   ├── api/                         # Retrofit client and API service interface
│   │   ├── auth/                        # TokenManager, BiometricHelper, Validators
│   │   ├── models/                      # User, AuthModels, Course
│   │   └── MainActivity.java            # Primary authentication activity
│   └── app/src/test/java/               # Android JUnit unit tests
├── .env.example                         # Environment template
└── README.md                            # Project overview and run guide
```

---

## 3. Getting Started

### Backend Setup
```bash
cd attendance-backend
# Activate virtual environment
.\.venv\Scripts\Activate.ps1

# Apply migrations
python manage.py migrate

# Seed initial test accounts (Admin, Lecturer, Student)
python manage.py seed_accounts

# Run test suite
python -m pytest -v

# Start development server
python manage.py runserver 0.0.0.0:8000
```

### Pre-seeded Accounts
- **Administrator**: `DBU2026ADMIN1` | Password: `AdminPass1234!`
- **Lecturer**: `DBU2026TECH1` | Password: `LecturerPass1234!`
- **Student**: `DBU2026STUD1` | Password: `StudentPass1234!`
- **Cs Department Head**: `DBU2026CS` | Password: `CsHeadPass1234!`

### Android Build & Test
```bash
cd Attendance_Managment
.\gradlew.bat test --no-daemon
```

## Phase 2 Status
The administrator backend and Android dashboard are implemented using the existing JWT/DBU authentication architecture.

- Real administrator dashboard statistics are loaded from Django database records.
- Departments, programs, semesters, courses, classrooms, schedules, enrollments and lecturer assignments use administrator-only APIs.
- User provisioning, activation/deactivation, password reset initiation and profile relationships are available.
- Audit logs are read-only and administrator operations are recorded without passwords or tokens.
- The Android app includes administrator dashboard, user management, academic management and audit activity screens.
- Android user management includes account creation, editing, role/status filtering, activation/deactivation and password-reset workflows.
- Android academic management includes create/edit JSON forms for departments, programs, semesters, courses, classrooms, schedules, enrollments and lecturer assignments, with confirmed destructive deletion.
- Department Head accounts are supported by the backend provisioning and profile architecture; Department Head dashboard functionality is intentionally not included in Phase 2.
- Backend API and database documentation is maintained in `docs/API_CONTRACT.md` and `docs/DATABASE_SCHEMA.md`.

## Phase 5 Status
The initial complete Student module backend and Android dashboard integration are implemented:

- Student-scoped dashboard, profile, enrolled courses, timetable, attendance, planner, calendar,
  assignment, examination and notification APIs are available.
- Official academic fields and attendance records remain read-only to students.
- Attendance disputes create auditable requests without mutating attendance.
- Personal planner tasks and notifications are isolated by `StudentProfile`.
- The Android student dashboard loads real profile, attendance and schedule data through JWT-authenticated Retrofit calls.
- Android unit tests and the debug APK build pass; manual emulator and physical-device testing remain to be performed.
