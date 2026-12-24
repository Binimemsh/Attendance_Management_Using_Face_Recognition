from django.db import models
from apps.accounts.models import StudentProfile
from apps.academics.models import Course
from apps.accounts.models import LecturerProfile
from apps.academics.models import Semester

class AttendanceSession(models.Model):
    RECOGNITION_STATUS_CHOICES = [
        ('NOT_STARTED', 'Not started'),
        ('QUEUED', 'Queued'),
        ('PROCESSING', 'Processing'), 
        ('COMPLETED', 'Completed'),
        ('FAILED', 'Failed'),
    ]
    course = models.ForeignKey(Course, on_delete=models.CASCADE)
    lecturer = models.ForeignKey(
        LecturerProfile, on_delete=models.SET_NULL, null=True, blank=True,
        related_name='attendance_sessions'
    )
    semester = models.ForeignKey(
        Semester, on_delete=models.SET_NULL, null=True, blank=True,
        related_name='attendance_sessions'
    )
    schedule = models.ForeignKey(
        'academics.ClassSchedule', on_delete=models.SET_NULL,
        null=True, blank=True, related_name='attendance_sessions'
    )
    academic_year = models.CharField(max_length=20, blank=True)
    title = models.CharField(max_length=150, blank=True)
    date = models.DateTimeField(auto_now_add=True)
    is_confirmed = models.BooleanField(default=False)
    recognition_status = models.CharField(
        max_length=20, choices=RECOGNITION_STATUS_CHOICES,
        default='NOT_STARTED'
    )

    def __str__(self):
        return f"Session: {self.course.code} on {self.date.strftime('%Y-%m-%d')}"

class AttendancePhoto(models.Model):
    session = models.ForeignKey(AttendanceSession, on_delete=models.CASCADE, related_name='photos')
    image = models.ImageField(upload_to='attendance_photos/')
    uploaded_at = models.DateTimeField(auto_now_add=True)


class AttendanceRecord(models.Model):
    STATUS_CHOICES = [
        ('PRESENT', 'Present'),
        ('ABSENT', 'Absent'),
        ('LATE', 'Late'),
        ('EXCUSED', 'Excused'),
    ]
    METHOD_CHOICES = [
        ('MANUAL', 'Manual'),
        ('FACE_RECOGNITION', 'Face recognition'),
        ('QR', 'QR code'),
        ('OTHER', 'Other'),
    ]

    student = models.ForeignKey(
        StudentProfile, on_delete=models.CASCADE, related_name='attendance_records'
    )
    session = models.ForeignKey(
        AttendanceSession, on_delete=models.CASCADE, related_name='attendance_records'
    )
    course = models.ForeignKey(
        Course, on_delete=models.CASCADE, related_name='attendance_records'
    )
    status = models.CharField(max_length=10, choices=STATUS_CHOICES)
    recording_method = models.CharField(
        max_length=20, choices=METHOD_CHOICES, default='MANUAL'
    )
    is_confirmed = models.BooleanField(default=False)
    recorded_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['-recorded_at']
        unique_together = ('student', 'session')

    def __str__(self):
        return f"{self.student.student_id} - {self.course.code}: {self.status}"


class AttendanceDispute(models.Model):
    STATUS_CHOICES = [
        ('PENDING', 'Pending'),
        ('UNDER_REVIEW', 'Under review'),
        ('APPROVED', 'Approved'),
        ('REJECTED', 'Rejected'),
    ]

    attendance = models.ForeignKey(
        AttendanceRecord, on_delete=models.CASCADE, related_name='disputes'
    )
    student = models.ForeignKey(
        StudentProfile, on_delete=models.CASCADE, related_name='attendance_disputes'
    )
    reason = models.CharField(max_length=100)
    explanation = models.TextField()
    status = models.CharField(max_length=20, choices=STATUS_CHOICES, default='PENDING')
    review_notes = models.TextField(blank=True)
    reviewed_by = models.ForeignKey(
        'accounts.User', on_delete=models.SET_NULL, null=True, blank=True,
        related_name='reviewed_attendance_disputes'
    )
    submitted_at = models.DateTimeField(auto_now_add=True)
    reviewed_at = models.DateTimeField(null=True, blank=True)

    class Meta:
        ordering = ['-submitted_at']

    def __str__(self):
        return f"Photo for Session {self.session.id}"
