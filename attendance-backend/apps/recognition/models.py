from django.db import models
from apps.accounts.models import StudentProfile
from django.utils import timezone

class RecognitionJob(models.Model):
    status = models.CharField(max_length=20, default='QUEUED')
    session = models.ForeignKey(
        'attendance.AttendanceSession', on_delete=models.CASCADE,
        null=True, blank=True, related_name='recognition_jobs'
    )
    provider = models.CharField(max_length=50, default='mock')
    provider_job_id = models.CharField(max_length=100, blank=True)
    response_payload = models.JSONField(default=dict, blank=True)
    error_message = models.TextField(blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)


class FaceEnrollment(models.Model):
    STATUS_CHOICES = [
        ('NOT_REGISTERED', 'Not registered'),
        ('PENDING_PROCESSING', 'Pending processing'),
        ('PENDING_VERIFICATION', 'Pending verification'),
        ('VERIFIED', 'Verified'),
        ('REJECTED', 'Rejected'),
        ('SUSPENDED', 'Suspended'),
    ]
    student = models.OneToOneField(
        StudentProfile, on_delete=models.CASCADE, related_name='face_enrollment'
    )
    status = models.CharField(max_length=25, choices=STATUS_CHOICES, default='NOT_REGISTERED')
    consent_given = models.BooleanField(default=False)
    consented_at = models.DateTimeField(null=True, blank=True)
    embedding = models.BinaryField(null=True, blank=True, editable=False)
    embedding_dimensions = models.PositiveSmallIntegerField(default=512)
    model_name = models.CharField(max_length=100, blank=True)
    model_threshold = models.FloatField(null=True, blank=True)
    rejection_reason = models.TextField(blank=True)
    submitted_at = models.DateTimeField(null=True, blank=True)
    reviewed_by = models.ForeignKey(
        'accounts.User', on_delete=models.SET_NULL, null=True, blank=True,
        related_name='reviewed_face_enrollments'
    )
    reviewed_at = models.DateTimeField(null=True, blank=True)
    withdrawn_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)


class FaceEnrollmentImage(models.Model):
    ANGLE_CHOICES = [
        ('FRONT', 'Front'),
        ('LEFT', 'Left'),
        ('RIGHT', 'Right'),
        ('OTHER', 'Other'),
    ]
    enrollment = models.ForeignKey(
        FaceEnrollment, on_delete=models.CASCADE, related_name='images'
    )
    image = models.ImageField(upload_to='face_enrollment/')
    sequence = models.PositiveSmallIntegerField(default=1)
    angle = models.CharField(max_length=10, choices=ANGLE_CHOICES, default='OTHER')
    uploaded_at = models.DateTimeField(auto_now_add=True)
    is_temporary = models.BooleanField(default=True)
    embedding = models.BinaryField(null=True, blank=True, editable=False)