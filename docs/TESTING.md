# Testing Strategy & Test Execution Guide

## 1. Test Standards & Mandates
- **No Mock Testing Claims**: Tests must be executed against real code using real test harnesses.
- **Backend Test Runner**: `pytest` with `pytest-django` against Django test database.
- **Android Test Runner**: JUnit 4 / AndroidX Test runner executed via `./gradlew test --no-daemon`.

## 2. Test Suites by Phase

### Phase 1: Authentication & Identity
- Backend:
  - `apps/accounts/tests/test_university_id.py`: DBU prefix format validation, regex constraints, duplicate rejection.
  - `apps/accounts/tests/test_passwords.py`: Length >= 12, complexity requirements, Django password hashing verification.
  - `apps/accounts/tests/test_auth_endpoints.py`: Login, refresh, logout, token blacklist, change password, password reset request/confirm, failed attempt lockout (5 tries -> locked), account deactivation.
- Android:
  - `UniversityIdValidatorTest`: Form validation for `DBU` prefix format.
  - `PasswordValidatorTest`: Complexity rules (length, uppercase, lowercase, numbers, special characters).
  - `TokenManagerTest`: Session token storage, retrieval, and clear logic.
  - `BiometricHelperTest`: Device biometric capability evaluation.

### Phase 2: Administrator Module
- Backend: Department, program, semester, course, classroom, schedule, enrollment, lecturer assignment CRUD and validation.
- Backend: Scheduling conflicts, duplicate enrollment/assignment, account provisioning, activation/deactivation, role restrictions, dashboard counts and immutable audit logs.
- Backend: Department Head provisioning, required department assignment, Department Head endpoint denial, department reassignment denial.
- Android: University ID and password validators plus administrator classroom capacity, course credit and bounded search validators.

### Actual Results
- Backend: `83 passed` on the Django pytest suite covering accounts, academics and audit tests.
- Phase 5: `88 passed` after adding student dashboard/profile/planner/course/notification isolation tests.
- Django: `manage.py check` passed; `makemigrations --check --dry-run` reported no changes.
- Android: `./gradlew test --no-daemon` completed successfully for debug and release unit test variants.

### Phase 3: Lecturer Module
- Course access, attendance session creation, photo uploads, mock recognition processing, proposal review, confirmation.

### Phase 4: Student Module
- Profile viewing, course enrollment, attendance viewing, dispute submission, academic planner tasks.

### Phase 5: Integration & Verification
- End-to-end integration workflows.
