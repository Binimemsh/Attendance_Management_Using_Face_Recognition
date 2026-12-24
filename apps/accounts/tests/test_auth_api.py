import pytest
from datetime import timedelta
from django.utils import timezone
from rest_framework.test import APIClient
from apps.accounts.models import User, StudentProfile, DeviceSession, PasswordResetToken


@pytest.mark.django_db
class TestAuthenticationAPI:

    def setup_method(self):
        self.client = APIClient()

        # Seed standard student user
        self.student = User.objects.create(
            university_id="DBU2026STUD1",
            username="DBU2026STUD1",
            email="student@dbu.edu.et",
            first_name="Dawit",
            last_name="Haile",
            role="STUDENT",
            is_active=True,
        )
        self.student.set_password("StudentPass1234!")
        self.student.save()
        StudentProfile.objects.create(
            user=self.student,
            student_id="DBU2026STUD1",
            department="Computer Science",
        )

        # Seed admin user
        self.admin = User.objects.create(
            university_id="DBU2026ADMIN1",
            username="DBU2026ADMIN1",
            email="admin@dbu.edu.et",
            first_name="Admin",
            last_name="Officer",
            role="ADMIN",
            is_staff=True,
        )
        self.admin.set_password("AdminPass1234!")
        self.admin.save()

    def test_login_success(self):
        response = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
            "device_id": "device-uuid-123",
            "device_name": "Google Pixel 8",
        }, format="json")

        assert response.status_code == 200
        data = response.json()
        assert "access" in data
        assert "refresh" in data
        assert data["user"]["university_id"] == "DBU2026STUD1"
        assert data["user"]["role"] == "STUDENT"

        # Verify device session created
        assert DeviceSession.objects.filter(user=self.student, device_id="device-uuid-123").exists()

    def test_login_invalid_password(self):
        response = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "WrongPassword123!",
        }, format="json")

        assert response.status_code == 401
        self.student.refresh_from_db()
        assert self.student.failed_login_attempts == 1

    def test_login_account_lockout_after_five_failed_attempts(self):
        for _ in range(5):
            self.client.post("/api/v1/auth/login/", {
                "university_id": "DBU2026STUD1",
                "password": "WrongPassword123!",
            }, format="json")

        self.student.refresh_from_db()
        assert self.student.failed_login_attempts >= 5
        assert self.student.is_locked_out() is True

        # Even with correct password, login is blocked
        response = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        assert response.status_code == 401
        assert "temporarily locked" in response.json()["detail"]

    def test_token_refresh(self):
        login_res = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        refresh_token = login_res.json()["refresh"]

        refresh_res = self.client.post("/api/v1/auth/refresh/", {
            "refresh": refresh_token,
        }, format="json")

        assert refresh_res.status_code == 200
        assert "access" in refresh_res.json()

    def test_token_logout_and_blacklisting(self):
        login_res = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        access_token = login_res.json()["access"]
        refresh_token = login_res.json()["refresh"]

        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access_token}")
        logout_res = self.client.post("/api/v1/auth/logout/", {
            "refresh": refresh_token,
        }, format="json")
        assert logout_res.status_code == 200

        # Attempting to refresh with the blacklisted token must fail
        self.client.credentials()
        bad_refresh = self.client.post("/api/v1/auth/refresh/", {
            "refresh": refresh_token,
        }, format="json")
        assert bad_refresh.status_code == 401

    def test_change_password(self):
        login_res = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        access_token = login_res.json()["access"]

        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access_token}")

        # Invalid old password
        res_fail = self.client.post("/api/v1/auth/change-password/", {
            "old_password": "WrongOldPassword1!",
            "new_password": "NewStrongPass2026!",
            "confirm_password": "NewStrongPass2026!",
        }, format="json")
        assert res_fail.status_code == 400

        # Successful change
        res_ok = self.client.post("/api/v1/auth/change-password/", {
            "old_password": "StudentPass1234!",
            "new_password": "NewStrongPass2026!",
            "confirm_password": "NewStrongPass2026!",
        }, format="json")
        assert res_ok.status_code == 200

        # Verify login works with new password
        self.client.credentials()
        new_login = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "NewStrongPass2026!",
        }, format="json")
        assert new_login.status_code == 200

    def test_password_reset_workflow(self):
        # 1. Public request does not expose reset tokens or account existence
        req_res = self.client.post("/api/v1/auth/password-reset/request/", {
            "university_id": "DBU2026STUD1",
            "email": "student@dbu.edu.et",
        }, format="json")
        assert req_res.status_code == 200
        assert "recovery_token" not in req_res.json()

    def test_first_login_password_change_returns_normal_session(self):
        self.student.must_change_password = True
        self.student.save(update_fields=['must_change_password'])
        login_res = self.client.post("/api/v1/auth/login/", {
            "username": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        assert login_res.status_code == 200
        access_token = login_res.json()["access"]
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access_token}")
        change_res = self.client.post("/api/v1/auth/first-login/change-password/", {
            "old_password": "StudentPass1234!",
            "new_password": "FirstLoginStrong2026!",
            "confirm_password": "FirstLoginStrong2026!",
            "device_id": "first-login-device",
            "device_name": "Test Phone",
        }, format="json")
        assert change_res.status_code == 200
        assert "access" in change_res.json()
        assert "refresh" in change_res.json()
        self.student.refresh_from_db()
        assert self.student.must_change_password is False
        assert self.student.password_changed_at is not None

    def test_deactivated_account_blocked(self):
        self.student.is_active = False
        self.student.save()

        response = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        assert response.status_code == 401
        assert "deactivated" in response.json()["detail"].lower()

    def test_get_user_profile(self):
        login_res = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        access_token = login_res.json()["access"]

        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access_token}")
        me_res = self.client.get("/api/v1/auth/me/")
        assert me_res.status_code == 200
        assert me_res.json()["university_id"] == "DBU2026STUD1"
        assert me_res.json()["student_profile"]["department"] == "Computer Science"

    def test_biometric_policy_endpoint(self):
        login_res = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        access_token = login_res.json()["access"]

        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access_token}")
        bio_res = self.client.get("/api/v1/auth/biometric-policy/")
        assert bio_res.status_code == 200
        data = bio_res.json()
        assert data["biometric_allowed"] is True
        assert "FINGERPRINT" in data["supported_types"]

    def test_account_provisioning_permissions(self):
        # Student cannot provision accounts
        login_student = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026STUD1",
            "password": "StudentPass1234!",
        }, format="json")
        stud_token = login_student.json()["access"]
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {stud_token}")

        prov_fail = self.client.post("/api/v1/auth/provision/", {
            "university_id": "DBU2026NEW1",
            "email": "new@dbu.edu.et",
            "first_name": "New",
            "last_name": "Student",
            "role": "STUDENT",
        }, format="json")
        assert prov_fail.status_code == 403

        # Admin can provision accounts
        login_admin = self.client.post("/api/v1/auth/login/", {
            "university_id": "DBU2026ADMIN1",
            "password": "AdminPass1234!",
        }, format="json")
        admin_token = login_admin.json()["access"]
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {admin_token}")

        prov_ok = self.client.post("/api/v1/auth/provision/", {
            "university_id": "DBU2026NEW1",
            "email": "new@dbu.edu.et",
            "first_name": "New",
            "last_name": "Student",
            "role": "STUDENT",
            "department": "Civil Engineering",
        }, format="json")
        assert prov_ok.status_code == 201
        new_user = User.objects.get(university_id="DBU2026NEW1")
        assert new_user.student_profile.department == "Civil Engineering"
        assert new_user.must_change_password is True
        assert new_user.username != new_user.university_id
        temp_password = prov_ok.json()["temporary_password"]
        assert len(temp_password) >= 16
        assert new_user.check_password(temp_password)
