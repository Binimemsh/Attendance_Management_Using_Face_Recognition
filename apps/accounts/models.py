import uuid
from datetime import timedelta
from django.db import models
from django.contrib.auth.models import AbstractUser
from django.utils import timezone
from .validators import validate_university_id


class User(AbstractUser):
    ROLE_CHOICES = (
        ('STUDENT', 'Student'),
        ('LECTURER', 'Lecturer'),
        ('DEPARTMENT_HEAD', 'Department Head'),
        ('ADMIN', 'Administrator'),
    )

    university_id = models.CharField(
        max_length=32,
        unique=True,
        db_index=True,
        validators=[validate_university_id],
        help_text="Institutional identifier, starting with 'DBU'."
    )
    role = models.CharField(max_length=20, choices=ROLE_CHOICES, default='STUDENT')
    phone_number = models.CharField(max_length=20, blank=True, null=True)
    failed_login_attempts = models.PositiveIntegerField(default=0)
    lockout_until = models.DateTimeField(null=True, blank=True)
    must_change_password = models.BooleanField(default=False)
    password_changed_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    def save(self, *args, **kwargs):
        if not self.username and self.university_id:
            self.username = self.university_id
        super().save(*args, **kwargs)

    def is_locked_out(self):
        """Returns True if the account is currently locked out."""
        if self.lockout_until and self.lockout_until > timezone.now():
            return True
        return False

    def record_failed_login(self, max_attempts=5, lockout_minutes=15):
        """Records a failed login attempt and locks account if threshold exceeded."""
        self.failed_login_attempts += 1
        if self.failed_login_attempts >= max_attempts:
            self.lockout_until = timezone.now() + timedelta(minutes=lockout_minutes)
        self.save(update_fields=['failed_login_attempts', 'lockout_until'])

    def reset_failed_logins(self):
        """Resets failed login attempts upon successful login."""
        if self.failed_login_attempts > 0 or self.lockout_until is not None:
            self.failed_login_attempts = 0
            self.lockout_until = None
            self.save(update_fields=['failed_login_attempts', 'lockout_until'])

    def __str__(self):
        return f"{self.university_id} ({self.get_role_display()})"


class StudentProfile(models.Model):
    STATUS_CHOICES = (
        ('ACTIVE', 'Active'),
        ('SUSPENDED', 'Suspended'),
        ('GRADUATED', 'Graduated'),
    )
    user = models.OneToOneField(User, on_delete=models.CASCADE, related_name='student_profile')
    student_id = models.CharField(max_length=32, unique=True)
    department = models.CharField(max_length=100)
    department_record = models.ForeignKey(
        'academics.Department', on_delete=models.PROTECT, null=True, blank=True,
        related_name='student_profiles'
    )
    program = models.ForeignKey(
        'academics.Program', on_delete=models.PROTECT, null=True, blank=True,
        related_name='student_profiles'
    )
    admission_year = models.PositiveIntegerField(default=2026)
    status = models.CharField(max_length=15, choices=STATUS_CHOICES, default='ACTIVE')
    profile_image = models.ImageField(
        upload_to='student_profiles/', null=True, blank=True
    )

    def __str__(self):
        return f"Student: {self.student_id} - {self.department}"


class LecturerProfile(models.Model):
    user = models.OneToOneField(User, on_delete=models.CASCADE, related_name='lecturer_profile')
    staff_id = models.CharField(max_length=32, unique=True)
    department = models.CharField(max_length=100)
    department_record = models.ForeignKey(
        'academics.Department', on_delete=models.PROTECT, null=True, blank=True,
        related_name='lecturer_profiles'
    )
    designation = models.CharField(max_length=50, default='Lecturer')

    def __str__(self):
        return f"Lecturer: {self.staff_id} - {self.designation}"


class DepartmentHeadProfile(models.Model):
    user = models.OneToOneField(
        User, on_delete=models.CASCADE, related_name='department_head_profile'
    )
    department = models.ForeignKey(
        'academics.Department', on_delete=models.PROTECT,
        related_name='department_heads'
    )
    head_id = models.CharField(max_length=32, unique=True)

    def __str__(self):
        return f"Department Head: {self.head_id} - {self.department.name}"


class AdminProfile(models.Model):
    PERMISSION_LEVELS = (
        ('SUPER_ADMIN', 'Super Admin'),
        ('ACADEMIC_ADMIN', 'Academic Admin'),
        ('REGISTRAR', 'Registrar'),
    )
    user = models.OneToOneField(User, on_delete=models.CASCADE, related_name='admin_profile')
    admin_id = models.CharField(max_length=32, unique=True)
    department = models.CharField(max_length=100, default='Academic Administration')
    permission_level = models.CharField(max_length=20, choices=PERMISSION_LEVELS, default='SUPER_ADMIN')

    def __str__(self):
        return f"Admin: {self.admin_id} - {self.permission_level}"


class DeviceSession(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(User, on_delete=models.CASCADE, related_name='device_sessions')
    device_id = models.CharField(max_length=128, blank=True)
    device_name = models.CharField(max_length=128, blank=True)
    refresh_token_jti = models.CharField(max_length=64, blank=True, db_index=True)
    ip_address = models.GenericIPAddressField(null=True, blank=True)
    user_agent = models.TextField(blank=True)
    last_active = models.DateTimeField(auto_now=True)
    created_at = models.DateTimeField(auto_now_add=True)
    is_revoked = models.BooleanField(default=False)

    def __str__(self):
        return f"Session: {self.user.university_id} on {self.device_name or 'Device'}"


class PasswordResetToken(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(User, on_delete=models.CASCADE, related_name='password_reset_tokens')
    token_hash = models.CharField(max_length=128, unique=True)
    created_at = models.DateTimeField(auto_now_add=True)
    expires_at = models.DateTimeField()
    is_used = models.BooleanField(default=False)

    def is_valid(self):
        return not self.is_used and timezone.now() < self.expires_at

    def __str__(self):
        return f"ResetToken for {self.user.university_id}"


class StudentNotification(models.Model):
    student = models.ForeignKey(
        'accounts.StudentProfile', on_delete=models.CASCADE,
        related_name='notifications'
    )
    title = models.CharField(max_length=200)
    description = models.TextField(blank=True)
    category = models.CharField(max_length=50, default='GENERAL')
    is_read = models.BooleanField(default=False)
    navigation_destination = models.CharField(max_length=255, blank=True)
    related_entity_type = models.CharField(max_length=100, blank=True)
    related_entity_id = models.CharField(max_length=64, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        ordering = ['-created_at']

    def __str__(self):
        return f"{self.student.student_id}: {self.title}"
