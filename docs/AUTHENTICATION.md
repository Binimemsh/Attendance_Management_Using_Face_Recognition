# Attendance Management System - Authentication Architecture & Security Specification

## 1. Overview
The Attendance Management System provides secure, role-based identity management for students, lecturers, and administrators. The authentication system uses **University ID** as the primary identifier (starting with prefix `DBU`), coupled with strong password requirements, JWT session tokens, and AndroidX Biometric device unlock.

---

## 2. University ID Specification
- **Prefix Requirement**: Must start with `DBU` (default university code; configurable via environment).
- **Format**: `^DBU[A-Za-z0-9_-]{4,20}$` (e.g., `DBU20260001`, `DBU-STAFF-102`).
- **Database Guarantee**: Unique constraint, case-insensitive index, indexed for high-performance lookup.
- **Account Creation**: Controlled strictly through administrative provisioning or institutional synchronization; self-registration of arbitrary university IDs is blocked.

---

## 3. Password Policy & Security Controls
- **Minimum Length**: 12 characters.
- **Complexity**: Must contain at least:
  - 1 uppercase letter (`A-Z`)
  - 1 lowercase letter (`a-z`)
  - 1 numeric digit (`0-9`)
  - 1 special character (`[!@#$%^&*(),.?":{}|<>]`)
- **Prohibited Passwords**: Checked against Django's common password validator and cannot contain user personal data (username/ID similarity validator).
- **Hashing**: PBKDF2 with SHA-256 (default Django hasher, work factor >= 720,000 iterations). Plaintext passwords are never logged or stored.
- **Account Lockout / Rate Limiting**:
  - After 5 consecutive failed login attempts, the account is locked for 15 minutes.
  - Successful authentication resets the failed counter to 0.
  - Authentication failure responses return a generic message ("Invalid university ID or password") to prevent username enumeration.

---

## 4. Android Biometric Unlock Specification
- **Scope**: Device biometric unlock (Fingerprint or eligible Android Face Unlock) is used exclusively as a convenient local unlock mechanism for existing sessions. It is completely independent of the classroom facial recognition attendance pipeline.
- **Security Boundaries**:
  - Raw biometric data and templates are never captured, stored, or sent to backend servers.
  - Device biometric unlock utilizes `androidx.biometric.BiometricPrompt` with `BIOMETRIC_STRONG`.
  - Android Keystore AES-256 GCM encrypted shared preferences (`EncryptedSharedPreferences`) store session tokens.
  - Initial authentication requires University ID and password before biometric unlock can be activated.
  - If a session expires or biometric unlock fails repeatedly, full credentials are required.

---

## 5. API Endpoints

Login accepts the generated `username` or, for backward compatibility, `university_id`.
Administrators never supply a client username during provisioning; the backend generates
a normalized unique username and cryptographically secure temporary password.

Temporary passwords contain at least 16 characters and all required character classes.
They are returned once in the account-creation response and are never stored or logged.

When `must_change_password` is true, JWT access is restricted to profile, logout, refresh,
and the first-login password-change endpoint. Normal application resources reject the
temporary session with HTTP 401.

### 5.1 POST `/api/v1/auth/login/`
Authenticates a user via `university_id` and `password`.
- **Request Body**:
  ```json
  {
    "university_id": "DBU20260001",
    "password": "StrongPassword123!",
    "device_id": "optional-uuid",
    "device_name": "Pixel 7"
  }
  ```
- **Response (200 OK)**:
  ```json
  {
    "access": "eyJhbGciOiJIUzI1Ni...",
    "refresh": "eyJhbGciOiJIUzI1Ni...",
    "user": {
      "id": 1,
      "university_id": "DBU20260001",
      "username": "DBU20260001",
      "email": "student@dbu.edu.et",
      "first_name": "Abebe",
      "last_name": "Bikila",
      "role": "STUDENT",
      "must_change_password": false
    }
  }
  ```

### 5.2 POST `/api/v1/auth/refresh/`
Refreshes an expired access token using a valid refresh token.
- **Request Body**:
  ```json
  {
    "refresh": "eyJhbGciOiJIUzI1Ni..."
  }
  ```

### 5.3 POST `/api/v1/auth/logout/`
Revokes the refresh token and registers it on the server token blacklist.
- **Request Body**:
  ```json
  {
    "refresh": "eyJhbGciOiJIUzI1Ni..."
  }
  ```

### 5.4 POST `/api/v1/auth/change-password/`
Changes password for an authenticated user.
- **Request Body**:
  ```json
  {
    "old_password": "CurrentPassword123!",
    "new_password": "NewStrongPassword456!",
    "confirm_password": "NewStrongPassword456!"
  }
  ```

### 5.4.1 POST `/api/v1/auth/first-login/change-password/`
Changes a mandatory temporary password and returns a normal access/refresh session.

### 5.5 POST `/api/v1/auth/provision/bulk/`
Imports an UTF-8 CSV of student or lecturer accounts. The CSV requires
`university_id`, `first_name`, `last_name`, and `role`; individual failures are reported
without rolling back successful rows.

### 5.6 GET/DELETE `/api/v1/auth/sessions/` and `/api/v1/auth/sessions/{session_id}/`
Lists or revokes the authenticated user's device sessions.

### 5.5 POST `/api/v1/auth/password-reset/request/`
Requests a secure recovery token for an account.
- **Request Body**:
  ```json
  {
    "university_id": "DBU20260001",
    "email": "student@dbu.edu.et"
  }
  ```

### 5.6 POST `/api/v1/auth/password-reset/confirm/`
Resets password using a verified recovery token.
- **Request Body**:
  ```json
  {
    "token": "secure-uuid-token",
    "new_password": "NewStrongPassword456!",
    "confirm_password": "NewStrongPassword456!"
  }
  ```

### 5.7 GET `/api/v1/auth/me/`
Retrieves current user identity, role, and linked profile.

### 5.8 GET `/api/v1/auth/biometric-policy/`
Retrieves institutional biometric session policies.
- **Response (200 OK)**:
  ```json
  {
    "biometric_allowed": true,
    "allowed_authenticators": ["BIOMETRIC_STRONG"],
    "max_session_days": 7,
    "require_password_after_days": 14,
    "policy_version": "1.0.0"
  }
  ```
