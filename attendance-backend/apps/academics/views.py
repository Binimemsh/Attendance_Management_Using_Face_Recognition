from rest_framework import viewsets, filters, status
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response
from django.db.models.deletion import ProtectedError
from apps.accounts.permissions import IsAdminRole
from apps.audit.models import audit_log
from .models import (
    Department, Program, Semester, Course, Classroom,
    ClassSchedule, Enrollment, LecturerAssignment
)
from .serializers import (
    DepartmentSerializer, ProgramSerializer, SemesterSerializer,
    CourseSerializer, ClassroomSerializer, ClassScheduleSerializer,
    EnrollmentSerializer, LecturerAssignmentSerializer
)

ADMIN_PERMS = [IsAuthenticated, IsAdminRole]


def _audit(request, action, instance, meta=None):
    audit_log(
        actor=request.user,
        action=action,
        target=instance,
        metadata=meta or {},
        request=request,
    )


# ─────────────────────────── Department ─────────────────────────────

class DepartmentViewSet(viewsets.ModelViewSet):
    queryset = Department.objects.all()
    serializer_class = DepartmentSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['name', 'code']
    ordering_fields = ['name', 'created_at']
    ordering = ['name']

    def perform_create(self, serializer):
        dept = serializer.save()
        _audit(self.request, 'DEPARTMENT_CREATED', dept, {'code': dept.code})

    def perform_update(self, serializer):
        dept = serializer.save()
        _audit(self.request, 'DEPARTMENT_UPDATED', dept, {'code': dept.code})

    def perform_destroy(self, instance):
        try:
            instance.delete()
        except ProtectedError:
            from rest_framework.exceptions import ValidationError
            raise ValidationError(
                {'detail': 'Department is referenced by academic records. Archive or deactivate it instead.'}
            )
        _audit(self.request, 'DEPARTMENT_DELETED', instance, {'code': instance.code})


# ─────────────────────────── Program ────────────────────────────────

class ProgramViewSet(viewsets.ModelViewSet):
    queryset = Program.objects.select_related('department').all()
    serializer_class = ProgramSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['name', 'code', 'department__name']
    ordering_fields = ['name', 'created_at']
    ordering = ['name']

    def get_queryset(self):
        qs = super().get_queryset()
        dept = self.request.query_params.get('department')
        if dept:
            qs = qs.filter(department_id=dept)
        return qs

    def perform_create(self, serializer):
        prog = serializer.save()
        _audit(self.request, 'PROGRAM_CREATED', prog, {'code': prog.code})

    def perform_update(self, serializer):
        prog = serializer.save()
        _audit(self.request, 'PROGRAM_UPDATED', prog, {'code': prog.code})

    def perform_destroy(self, instance):
        try:
            instance.delete()
        except ProtectedError:
            from rest_framework.exceptions import ValidationError
            raise ValidationError(
                {'detail': 'Program is referenced by academic records. Set it inactive instead.'}
            )
        _audit(self.request, 'PROGRAM_DELETED', instance, {'code': instance.code})


# ─────────────────────────── Semester ───────────────────────────────

class SemesterViewSet(viewsets.ModelViewSet):
    queryset = Semester.objects.all()
    serializer_class = SemesterSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['name', 'academic_year']
    ordering_fields = ['academic_year', 'start_date']
    ordering = ['-academic_year', 'name']

    def perform_create(self, serializer):
        sem = serializer.save()
        _audit(self.request, 'SEMESTER_CREATED', sem)

    def perform_update(self, serializer):
        sem = serializer.save()
        _audit(self.request, 'SEMESTER_UPDATED', sem)

    def perform_destroy(self, instance):
        _audit(self.request, 'SEMESTER_DELETED', instance)
        instance.delete()


# ─────────────────────────── Course ─────────────────────────────────

class CourseViewSet(viewsets.ModelViewSet):
    queryset = Course.objects.select_related('department', 'program').all()
    serializer_class = CourseSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['code', 'title', 'department__name']
    ordering_fields = ['code', 'title', 'created_at']
    ordering = ['code']

    def get_queryset(self):
        qs = super().get_queryset()
        dept = self.request.query_params.get('department')
        prog = self.request.query_params.get('program')
        status = self.request.query_params.get('status')
        if dept:
            qs = qs.filter(department_id=dept)
        if prog:
            qs = qs.filter(program_id=prog)
        if status:
            qs = qs.filter(status=status.upper())
        return qs

    def perform_create(self, serializer):
        course = serializer.save()
        _audit(self.request, 'COURSE_CREATED', course, {'code': course.code})

    def perform_update(self, serializer):
        course = serializer.save()
        _audit(self.request, 'COURSE_UPDATED', course, {'code': course.code})

    def perform_destroy(self, instance):
        try:
            instance.delete()
        except ProtectedError:
            from rest_framework.exceptions import ValidationError
            raise ValidationError(
                {'detail': 'Course is referenced by enrollment or academic history. Set it inactive instead.'}
            )
        _audit(self.request, 'COURSE_DELETED', instance, {'code': instance.code})


# ─────────────────────────── Classroom ──────────────────────────────

class ClassroomViewSet(viewsets.ModelViewSet):
    queryset = Classroom.objects.all()
    serializer_class = ClassroomSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['name', 'building']
    ordering_fields = ['building', 'name']
    ordering = ['building', 'name']

    def perform_create(self, serializer):
        room = serializer.save()
        _audit(self.request, 'CLASSROOM_CREATED', room)

    def perform_update(self, serializer):
        room = serializer.save()
        _audit(self.request, 'CLASSROOM_UPDATED', room)

    def perform_destroy(self, instance):
        _audit(self.request, 'CLASSROOM_DELETED', instance)
        instance.delete()


# ─────────────────────────── ClassSchedule ──────────────────────────

class ClassScheduleViewSet(viewsets.ModelViewSet):
    queryset = ClassSchedule.objects.select_related(
        'course', 'lecturer__user', 'classroom', 'semester').all()
    serializer_class = ClassScheduleSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['course__code', 'course__title', 'lecturer__staff_id']
    ordering_fields = ['day_of_week', 'start_time']
    ordering = ['day_of_week', 'start_time']

    def get_queryset(self):
        qs = super().get_queryset()
        semester = self.request.query_params.get('semester')
        lecturer = self.request.query_params.get('lecturer')
        if semester:
            qs = qs.filter(semester_id=semester)
        if lecturer:
            qs = qs.filter(lecturer_id=lecturer)
        return qs

    def perform_create(self, serializer):
        sched = serializer.save()
        _audit(self.request, 'SCHEDULE_CREATED', sched,
               {'course': sched.course.code, 'day': sched.day_of_week})

    def perform_update(self, serializer):
        sched = serializer.save()
        _audit(self.request, 'SCHEDULE_UPDATED', sched,
               {'course': sched.course.code})

    def perform_destroy(self, instance):
        _audit(self.request, 'SCHEDULE_DELETED', instance)
        instance.delete()


# ─────────────────────────── Enrollment ─────────────────────────────

class EnrollmentViewSet(viewsets.ModelViewSet):
    queryset = Enrollment.objects.select_related(
        'student__user', 'course', 'semester').all()
    serializer_class = EnrollmentSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['student__student_id', 'student__user__first_name', 'course__code']
    ordering_fields = ['date_enrolled']
    ordering = ['-date_enrolled']

    def get_queryset(self):
        qs = super().get_queryset()
        student = self.request.query_params.get('student')
        course = self.request.query_params.get('course')
        semester = self.request.query_params.get('semester')
        if student:
            qs = qs.filter(student_id=student)
        if course:
            qs = qs.filter(course_id=course)
        if semester:
            qs = qs.filter(semester_id=semester)
        return qs

    def perform_create(self, serializer):
        enr = serializer.save()
        _audit(self.request, 'STUDENT_ENROLLED', enr,
               {'student': enr.student.student_id, 'course': enr.course.code})

    def perform_update(self, serializer):
        enr = serializer.save()
        _audit(self.request, 'ENROLLMENT_UPDATED', enr)

    def perform_destroy(self, instance):
        _audit(self.request, 'ENROLLMENT_DELETED', instance)
        instance.delete()


# ─────────────────────────── LecturerAssignment ──────────────────────

class LecturerAssignmentViewSet(viewsets.ModelViewSet):
    queryset = LecturerAssignment.objects.select_related(
        'lecturer__user', 'course', 'semester').all()
    serializer_class = LecturerAssignmentSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['lecturer__staff_id', 'course__code', 'course__title']
    ordering_fields = ['created_at']
    ordering = ['-created_at']

    def get_queryset(self):
        qs = super().get_queryset()
        lecturer = self.request.query_params.get('lecturer')
        course = self.request.query_params.get('course')
        semester = self.request.query_params.get('semester')
        if lecturer:
            qs = qs.filter(lecturer_id=lecturer)
        if course:
            qs = qs.filter(course_id=course)
        if semester:
            qs = qs.filter(semester_id=semester)
        return qs

    def perform_create(self, serializer):
        asgn = serializer.save()
        _audit(self.request, 'LECTURER_ASSIGNED', asgn,
               {'lecturer': asgn.lecturer.staff_id, 'course': asgn.course.code})

    def perform_update(self, serializer):
        asgn = serializer.save()
        _audit(self.request, 'ASSIGNMENT_UPDATED', asgn)

    def perform_destroy(self, instance):
        _audit(self.request, 'ASSIGNMENT_DELETED', instance)
        instance.delete()
