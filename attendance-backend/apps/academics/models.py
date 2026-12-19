from django.db import models
from django.core.exceptions import ValidationError
from apps.accounts.models import StudentProfile, LecturerProfile


# ─────────────────────────── Department ─────────────────────────────

class Department(models.Model):
    STATUS_CHOICES = [('ACTIVE', 'Active'), ('INACTIVE', 'Inactive')]

    name = models.CharField(max_length=150, unique=True)
    code = models.CharField(max_length=20, unique=True)
    description = models.TextField(blank=True)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='ACTIVE')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['name']
        indexes = [models.Index(fields=['code', 'status'], name='dept_code_status_idx')]

    def __str__(self):
        return f"{self.code} – {self.name}"


# ─────────────────────────── Program ────────────────────────────────

class Program(models.Model):
    DEGREE_CHOICES = [
        ('CERTIFICATE', 'Certificate'),
        ('DIPLOMA', 'Diploma'),
        ('BACHELOR', 'Bachelor'),
        ('MASTER', 'Master'),
        ('PHD', 'PhD'),
    ]
    STATUS_CHOICES = [('ACTIVE', 'Active'), ('INACTIVE', 'Inactive')]

    name = models.CharField(max_length=150)
    code = models.CharField(max_length=20, unique=True)
    department = models.ForeignKey(Department, on_delete=models.PROTECT,
                                   related_name='programs')
    degree_level = models.CharField(max_length=15, choices=DEGREE_CHOICES,
                                    default='BACHELOR')
    duration_years = models.PositiveSmallIntegerField(default=4)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='ACTIVE')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['name']
        unique_together = ('name', 'department')

    def __str__(self):
        return f"{self.code} – {self.name}"


# ─────────────────────────── Semester ───────────────────────────────

class Semester(models.Model):
    STATUS_CHOICES = [
        ('UPCOMING', 'Upcoming'),
        ('ACTIVE', 'Active'),
        ('COMPLETED', 'Completed'),
    ]

    name = models.CharField(max_length=100)          # e.g. "Semester 1"
    academic_year = models.CharField(max_length=20)  # e.g. "2025/2026"
    start_date = models.DateField()
    end_date = models.DateField()
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='UPCOMING')
    is_current = models.BooleanField(default=False)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['-academic_year', 'name']
        unique_together = ('name', 'academic_year')

    def clean(self):
        if self.end_date and self.start_date and self.end_date <= self.start_date:
            raise ValidationError("End date must be after start date.")

    def save(self, *args, **kwargs):
        # Only one semester can be current at a time
        if self.is_current:
            Semester.objects.exclude(pk=self.pk).update(is_current=False)
        super().save(*args, **kwargs)

    def __str__(self):
        return f"{self.name} – {self.academic_year}"


# ─────────────────────────── Course ─────────────────────────────────

class Course(models.Model):
    STATUS_CHOICES = [('ACTIVE', 'Active'), ('INACTIVE', 'Inactive')]

    code = models.CharField(max_length=20, unique=True)
    title = models.CharField(max_length=150)
    credit_hours = models.PositiveSmallIntegerField(default=3)
    department = models.ForeignKey(Department, on_delete=models.PROTECT,
                                   related_name='courses', null=True, blank=True)
    program = models.ForeignKey(Program, on_delete=models.SET_NULL,
                                related_name='courses', null=True, blank=True)
    description = models.TextField(blank=True)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='ACTIVE')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['code']
        indexes = [models.Index(fields=['department', 'status'], name='course_dept_status_idx')]

    def clean(self):
        if self.program and self.department and self.program.department_id != self.department_id:
            raise ValidationError("Course program must belong to the selected department.")

    def __str__(self):
        return f"{self.code} – {self.title}"


# ─────────────────────────── Classroom ──────────────────────────────

class Classroom(models.Model):
    ROOM_TYPE_CHOICES = [
        ('LECTURE', 'Lecture Hall'),
        ('LAB', 'Laboratory'),
        ('SEMINAR', 'Seminar Room'),
        ('STUDIO', 'Studio'),
    ]

    name = models.CharField(max_length=50)       # e.g. "B-101"
    building = models.CharField(max_length=100)
    capacity = models.PositiveIntegerField(default=50)
    room_type = models.CharField(max_length=10, choices=ROOM_TYPE_CHOICES, default='LECTURE')
    is_available = models.BooleanField(default=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['building', 'name']
        unique_together = ('name', 'building')

    def __str__(self):
        return f"{self.name} ({self.building})"


# ─────────────────────────── ClassSchedule ──────────────────────────

class ClassSchedule(models.Model):
    DAY_CHOICES = [
        ('MON', 'Monday'),
        ('TUE', 'Tuesday'),
        ('WED', 'Wednesday'),
        ('THU', 'Thursday'),
        ('FRI', 'Friday'),
        ('SAT', 'Saturday'),
        ('SUN', 'Sunday'),
    ]

    course = models.ForeignKey(Course, on_delete=models.CASCADE, related_name='schedules')
    lecturer = models.ForeignKey(LecturerProfile, on_delete=models.SET_NULL,
                                 null=True, related_name='schedules')
    classroom = models.ForeignKey(Classroom, on_delete=models.SET_NULL,
                                  null=True, related_name='schedules')
    semester = models.ForeignKey(Semester, on_delete=models.CASCADE, related_name='schedules')
    academic_year = models.CharField(max_length=20)
    day_of_week = models.CharField(max_length=3, choices=DAY_CHOICES)
    start_time = models.TimeField()
    end_time = models.TimeField()
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['day_of_week', 'start_time']

    def clean(self):
        if self.end_time and self.start_time and self.end_time <= self.start_time:
            raise ValidationError("End time must be after start time.")
        self._check_conflicts()

    def _check_conflicts(self):
        """Check for lecturer and classroom time conflicts."""
        overlapping = ClassSchedule.objects.filter(
            semester=self.semester,
            day_of_week=self.day_of_week,
        ).exclude(pk=self.pk)

        def times_overlap(s):
            return s.start_time < self.end_time and s.end_time > self.start_time

        for s in overlapping:
            if times_overlap(s):
                if s.course_id == self.course_id:
                    raise ValidationError(
                        f"Course already has a class at this time: {s.course.code}.")
                if self.lecturer and s.lecturer == self.lecturer:
                    raise ValidationError(
                        f"Lecturer already has a class at this time: {s.course.code}.")
                if self.classroom and s.classroom == self.classroom:
                    raise ValidationError(
                        f"Classroom already booked at this time: {s.course.code}.")

    def __str__(self):
        return (f"{self.course.code} | {self.get_day_of_week_display()} "
                f"{self.start_time}–{self.end_time}")


# ─────────────────────────── Enrollment ─────────────────────────────

class Enrollment(models.Model):
    STATUS_CHOICES = [
        ('ENROLLED', 'Enrolled'),
        ('DROPPED', 'Dropped'),
        ('COMPLETED', 'Completed'),
    ]

    student = models.ForeignKey(StudentProfile, on_delete=models.CASCADE,
                                related_name='enrollments')
    course = models.ForeignKey(Course, on_delete=models.CASCADE,
                               related_name='enrollments')
    semester = models.ForeignKey(Semester, on_delete=models.CASCADE,
                                 related_name='enrollments')
    academic_year = models.CharField(max_length=20)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='ENROLLED')
    date_enrolled = models.DateField(auto_now_add=True)

    class Meta:
        ordering = ['-date_enrolled']
        unique_together = ('student', 'course', 'semester')

    def __str__(self):
        return f"{self.student.student_id} → {self.course.code} [{self.semester}]"


# ─────────────────────────── LecturerAssignment ──────────────────────

class LecturerAssignment(models.Model):
    STATUS_CHOICES = [
        ('ASSIGNED', 'Assigned'),
        ('REMOVED', 'Removed'),
    ]

    lecturer = models.ForeignKey(LecturerProfile, on_delete=models.CASCADE,
                                 related_name='assignments')
    course = models.ForeignKey(Course, on_delete=models.CASCADE,
                               related_name='lecturer_assignments')
    semester = models.ForeignKey(Semester, on_delete=models.CASCADE,
                                 related_name='lecturer_assignments')
    academic_year = models.CharField(max_length=20)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='ASSIGNED')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['-created_at']
        unique_together = ('lecturer', 'course', 'semester')

    def __str__(self):
        return f"{self.lecturer.staff_id} → {self.course.code} [{self.semester}]"


class PersonalPlannerTask(models.Model):
    CATEGORY_CHOICES = [
        ('STUDY', 'Study'),
        ('ASSIGNMENT', 'Assignment'),
        ('PROJECT', 'Project'),
        ('EXAM_PREPARATION', 'Exam preparation'),
        ('PRESENTATION', 'Presentation'),
        ('FINAL_YEAR_PROJECT', 'Final year project'),
        ('PERSONAL', 'Personal'),
    ]
    PRIORITY_CHOICES = [
        ('LOW', 'Low'),
        ('MEDIUM', 'Medium'),
        ('HIGH', 'High'),
        ('URGENT', 'Urgent'),
    ]
    STATUS_CHOICES = [
        ('PENDING', 'Pending'),
        ('IN_PROGRESS', 'In progress'),
        ('COMPLETED', 'Completed'),
        ('CANCELLED', 'Cancelled'),
    ]

    student = models.ForeignKey(
        StudentProfile, on_delete=models.CASCADE, related_name='planner_tasks'
    )
    title = models.CharField(max_length=200)
    description = models.TextField(blank=True)
    category = models.CharField(max_length=25, choices=CATEGORY_CHOICES, default='STUDY')
    due_date = models.DateField(null=True, blank=True)
    due_time = models.TimeField(null=True, blank=True)
    priority = models.CharField(max_length=10, choices=PRIORITY_CHOICES, default='MEDIUM')
    status = models.CharField(max_length=15, choices=STATUS_CHOICES, default='PENDING')
    reminder_enabled = models.BooleanField(default=False)
    reminder_minutes_before = models.PositiveIntegerField(default=30)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['due_date', 'due_time', '-priority', '-created_at']

    def __str__(self):
        return f"{self.student.student_id}: {self.title}"


class Assignment(models.Model):
    STATUS_CHOICES = [
        ('UPCOMING', 'Upcoming'),
        ('OPEN', 'Open'),
        ('CLOSED', 'Closed'),
        ('COMPLETED', 'Completed'),
    ]
    course = models.ForeignKey(Course, on_delete=models.CASCADE, related_name='assignments')
    lecturer = models.ForeignKey(
        LecturerProfile, on_delete=models.SET_NULL, null=True, blank=True,
        related_name='created_assignments'
    )
    semester = models.ForeignKey(
        Semester, on_delete=models.SET_NULL, null=True, blank=True,
        related_name='assignments'
    )
    title = models.CharField(max_length=200)
    description = models.TextField(blank=True)
    issue_date = models.DateField(null=True, blank=True)
    deadline = models.DateTimeField(null=True, blank=True)
    max_marks = models.DecimalField(max_digits=6, decimal_places=2, null=True, blank=True)
    instructions = models.TextField(blank=True)
    status = models.CharField(max_length=10, choices=STATUS_CHOICES, default='OPEN')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['deadline', 'title']


class Examination(models.Model):
    TYPE_CHOICES = [
        ('QUIZ', 'Quiz'),
        ('MIDTERM', 'Midterm'),
        ('FINAL', 'Final'),
        ('PRACTICAL', 'Practical'),
        ('OTHER', 'Other'),
    ]
    course = models.ForeignKey(Course, on_delete=models.CASCADE, related_name='examinations')
    semester = models.ForeignKey(
        Semester, on_delete=models.SET_NULL, null=True, blank=True,
        related_name='examinations'
    )
    examination_type = models.CharField(max_length=10, choices=TYPE_CHOICES)
    date = models.DateField()
    start_time = models.TimeField()
    end_time = models.TimeField()
    location = models.CharField(max_length=150, blank=True)
    instructions = models.TextField(blank=True)
    status = models.CharField(max_length=15, default='SCHEDULED')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['date', 'start_time', 'course']


class AcademicCalendarEvent(models.Model):
    CATEGORY_CHOICES = [
        ('SEMESTER_START', 'Semester start'),
        ('SEMESTER_END', 'Semester end'),
        ('REGISTRATION', 'Registration'),
        ('EXAMINATION', 'Examination period'),
        ('HOLIDAY', 'Holiday'),
        ('UNIVERSITY_EVENT', 'University event'),
        ('DEADLINE', 'Academic deadline'),
        ('OTHER', 'Other'),
    ]
    title = models.CharField(max_length=200)
    description = models.TextField(blank=True)
    category = models.CharField(max_length=30, choices=CATEGORY_CHOICES)
    start_date = models.DateField()
    end_date = models.DateField(null=True, blank=True)
    is_all_day = models.BooleanField(default=True)
    start_time = models.TimeField(null=True, blank=True)
    end_time = models.TimeField(null=True, blank=True)
    status = models.CharField(max_length=15, default='SCHEDULED')
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ['start_date', 'start_time', 'title']

    def clean(self):
        if self.end_date and self.end_date < self.start_date:
            raise ValidationError('End date must not be before start date.')
