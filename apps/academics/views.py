from rest_framework import viewsets, filters, status
from rest_framework.views import APIView
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response
from django.db.models.deletion import ProtectedError
from apps.accounts.permissions import IsAdminRole, IsStudentRole
from apps.audit.models import audit_log
from .models import (
    Department, Program, Semester, Course, Classroom,
    ClassSchedule, Enrollment, LecturerAssignment,
    PersonalPlannerTask, Assignment, Examination
    , AcademicCalendarEvent
)
from .serializers import (
    DepartmentSerializer, ProgramSerializer, SemesterSerializer,
    CourseSerializer, ClassroomSerializer, ClassScheduleSerializer,
    EnrollmentSerializer, LecturerAssignmentSerializer
    , AcademicCalendarEventSerializer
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


class AcademicCalendarEventViewSet(viewsets.ModelViewSet):
    queryset = AcademicCalendarEvent.objects.all()
    serializer_class = AcademicCalendarEventSerializer
    permission_classes = ADMIN_PERMS
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['title', 'description', 'category']
    ordering_fields = ['start_date', 'end_date', 'created_at']
    ordering = ['start_date', 'title']

    def perform_create(self, serializer):
        event = serializer.save()
        _audit(self.request, 'ACADEMIC_CALENDAR_EVENT_CREATED', event)

    def perform_update(self, serializer):
        event = serializer.save()
        _audit(self.request, 'ACADEMIC_CALENDAR_EVENT_UPDATED', event)

    def perform_destroy(self, instance):
        _audit(self.request, 'ACADEMIC_CALENDAR_EVENT_DELETED', instance)
        instance.delete()


class StudentCourseListView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        profile = request.user.student_profile
        qs = Enrollment.objects.filter(
            student=profile, status='ENROLLED'
        ).select_related(
            'course', 'course__department', 'course__program',
            'semester'
        )
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                course__code__icontains=search
            ) | qs.filter(course__title__icontains=search)
        semester = request.query_params.get('semester')
        if semester:
            qs = qs.filter(semester_id=semester)

        from apps.attendance.models import AttendanceRecord
        data = []
        for enrollment in qs:
            records = AttendanceRecord.objects.filter(
                student=profile, course=enrollment.course
            )
            eligible = records.exclude(status='EXCUSED').count()
            present = records.filter(status__in=('PRESENT', 'LATE')).count()
            percentage = round((present / eligible) * 100, 2) if eligible else None
            lecturer = LecturerAssignment.objects.filter(
                course=enrollment.course, semester=enrollment.semester,
                status='ASSIGNED'
            ).select_related('lecturer__user').first()
            data.append({
                'enrollment_id': enrollment.id,
                'course_id': enrollment.course.id,
                'code': enrollment.course.code,
                'title': enrollment.course.title,
                'credit_hours': enrollment.course.credit_hours,
                'department': enrollment.course.department.name if enrollment.course.department else None,
                'program': enrollment.course.program.name if enrollment.course.program else None,
                'academic_year': enrollment.academic_year,
                'semester': enrollment.semester.name,
                'lecturer': (
                    f"{lecturer.lecturer.user.first_name} {lecturer.lecturer.user.last_name}".strip()
                    if lecturer else None
                ),
                'attendance_percentage': percentage,
            })
        return Response(data)


class StudentCourseDetailView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request, course_id):
        enrollment = Enrollment.objects.filter(
            student=request.user.student_profile,
            course_id=course_id,
            status='ENROLLED'
        ).select_related('course', 'course__department', 'course__program', 'semester').first()
        if not enrollment:
            return Response({'detail': 'Course not found or not enrolled.'}, status=status.HTTP_404_NOT_FOUND)
        course = enrollment.course
        lecturer = LecturerAssignment.objects.filter(
            course=course, semester=enrollment.semester, status='ASSIGNED'
        ).select_related('lecturer__user').first()
        return Response({
            'id': course.id,
            'code': course.code,
            'title': course.title,
            'credit_hours': course.credit_hours,
            'description': course.description,
            'department': course.department.name if course.department else None,
            'program': course.program.name if course.program else None,
            'academic_year': enrollment.academic_year,
            'semester': enrollment.semester.name,
            'lecturer': (
                f"{lecturer.lecturer.user.first_name} {lecturer.lecturer.user.last_name}".strip()
                if lecturer else None
            ),
        })


class StudentCourseScheduleView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request, course_id):
        if not Enrollment.objects.filter(
            student=request.user.student_profile,
            course_id=course_id,
            status='ENROLLED'
        ).exists():
            return Response({'detail': 'Course not found or not enrolled.'}, status=status.HTTP_404_NOT_FOUND)
        schedules = ClassSchedule.objects.filter(course_id=course_id).select_related(
            'lecturer__user', 'classroom', 'semester'
        ).order_by('day_of_week', 'start_time')
        return Response([{
            'id': item.id,
            'day_of_week': item.day_of_week,
            'start_time': item.start_time.isoformat(),
            'end_time': item.end_time.isoformat(),
            'lecturer': (
                f"{item.lecturer.user.first_name} {item.lecturer.user.last_name}".strip()
                if item.lecturer else None
            ),
            'classroom': str(item.classroom) if item.classroom else None,
            'academic_year': item.academic_year,
            'semester': item.semester.name,
        } for item in schedules])


class StudentScheduleView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        from django.utils import timezone
        import datetime

        profile = request.user.student_profile
        course_ids = Enrollment.objects.filter(
            student=profile, status='ENROLLED'
        ).values_list('course_id', flat=True)
        qs = ClassSchedule.objects.filter(course_id__in=course_ids).select_related(
            'course', 'lecturer__user', 'classroom', 'semester'
        )
        semester = request.query_params.get('semester')
        if semester:
            qs = qs.filter(semester_id=semester)
        date = request.query_params.get('date')
        if date:
            try:
                day = datetime.date.fromisoformat(date)
                qs = qs.filter(day_of_week=day.strftime('%a').upper()[:3])
            except ValueError:
                return Response({'detail': 'Invalid date. Use YYYY-MM-DD.'}, status=status.HTTP_400_BAD_REQUEST)
        qs = qs.order_by('day_of_week', 'start_time')
        return Response([{
            'id': item.id,
            'course_id': item.course_id,
            'course_code': item.course.code,
            'course_title': item.course.title,
            'lecturer': (
                f"{item.lecturer.user.first_name} {item.lecturer.user.last_name}".strip()
                if item.lecturer else None
            ),
            'classroom': str(item.classroom) if item.classroom else None,
            'day_of_week': item.day_of_week,
            'start_time': item.start_time.isoformat(),
            'end_time': item.end_time.isoformat(),
            'academic_year': item.academic_year,
            'semester': item.semester.name,
        } for item in qs])


class StudentScheduleTodayView(StudentScheduleView):
    def get(self, request):
        from django.utils import timezone
        request.GET = request.GET.copy()
        request.GET['date'] = timezone.localdate().isoformat()
        return super().get(request)


class StudentScheduleWeekView(StudentScheduleView):
    pass


class StudentPlannerView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        qs = PersonalPlannerTask.objects.filter(student=request.user.student_profile)
        category = request.query_params.get('category')
        task_status = request.query_params.get('status')
        if category:
            qs = qs.filter(category=category.upper())
        if task_status:
            qs = qs.filter(status=task_status.upper())
        sort = request.query_params.get('sort')
        if sort == 'deadline':
            qs = qs.order_by('due_date', 'due_time')
        return Response([self.serialize(item) for item in qs])

    def post(self, request):
        allowed = {
            'title', 'description', 'category', 'due_date', 'due_time',
            'priority', 'status', 'reminder_enabled', 'reminder_minutes_before'
        }
        data = {key: value for key, value in request.data.items() if key in allowed}
        if not data.get('title'):
            return Response({'title': 'This field is required.'}, status=status.HTTP_400_BAD_REQUEST)
        item = PersonalPlannerTask.objects.create(
            student=request.user.student_profile, **data
        )
        return Response(self.serialize(item), status=status.HTTP_201_CREATED)

    @staticmethod
    def serialize(item):
        return {
            'id': item.id,
            'title': item.title,
            'description': item.description,
            'category': item.category,
            'due_date': item.due_date,
            'due_time': item.due_time,
            'priority': item.priority,
            'status': item.status,
            'reminder_enabled': item.reminder_enabled,
            'reminder_minutes_before': item.reminder_minutes_before,
            'created_at': item.created_at,
            'updated_at': item.updated_at,
        }


class StudentPlannerDetailView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get_object(self, request, task_id):
        return PersonalPlannerTask.objects.filter(
            pk=task_id, student=request.user.student_profile
        ).first()

    def get(self, request, task_id):
        item = self.get_object(request, task_id)
        if not item:
            return Response({'detail': 'Task not found.'}, status=status.HTTP_404_NOT_FOUND)
        return Response(StudentPlannerView.serialize(item))

    def patch(self, request, task_id):
        item = self.get_object(request, task_id)
        if not item:
            return Response({'detail': 'Task not found.'}, status=status.HTTP_404_NOT_FOUND)
        allowed = {
            'title', 'description', 'category', 'due_date', 'due_time',
            'priority', 'status', 'reminder_enabled', 'reminder_minutes_before'
        }
        for field, value in request.data.items():
            if field in allowed:
                setattr(item, field, value)
        item.save()
        return Response(StudentPlannerView.serialize(item))

    def delete(self, request, task_id):
        item = self.get_object(request, task_id)
        if not item:
            return Response({'detail': 'Task not found.'}, status=status.HTTP_404_NOT_FOUND)
        item.delete()
        return Response(status=status.HTTP_204_NO_CONTENT)


class StudentCalendarView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        import datetime
        from django.utils import timezone

        profile = request.user.student_profile
        course_ids = Enrollment.objects.filter(
            student=profile, status='ENROLLED'
        ).values_list('course_id', flat=True)

        start = request.query_params.get('start')
        end = request.query_params.get('end')
        try:
            start_date = datetime.date.fromisoformat(start) if start else timezone.localdate()
            end_date = datetime.date.fromisoformat(end) if end else start_date
        except ValueError:
            return Response({'detail': 'Invalid date range.'}, status=status.HTTP_400_BAD_REQUEST)

        events = []
        for event in AcademicCalendarEvent.objects.all():
            event_end = event.end_date or event.start_date
            if start_date <= event_end and end_date >= event.start_date:
                events.append({
                    'source': 'OFFICIAL',
                    'category': event.category,
                    'title': event.title,
                    'date': event.start_date.isoformat(),
                    'end_date': event_end.isoformat(),
                    'start_time': event.start_time.isoformat() if event.start_time else None,
                    'end_time': event.end_time.isoformat() if event.end_time else None,
                    'course_id': None,
                    'location': None,
                    'description': event.description,
                })
        for schedule in ClassSchedule.objects.filter(
            course_id__in=course_ids
        ).select_related('course', 'lecturer__user', 'classroom'):
            for offset in range((end_date - start_date).days + 1):
                date = start_date + datetime.timedelta(days=offset)
                if date.strftime('%a').upper()[:3] == schedule.day_of_week:
                    events.append({
                        'source': 'OFFICIAL',
                        'category': 'LECTURE',
                        'title': schedule.course.title,
                        'date': date.isoformat(),
                        'start_time': schedule.start_time.isoformat(),
                        'end_time': schedule.end_time.isoformat(),
                        'course_id': schedule.course_id,
                        'location': str(schedule.classroom) if schedule.classroom else None,
                    })

        for assignment in Assignment.objects.filter(
            course_id__in=course_ids,
            deadline__isnull=False
        ).select_related('course'):
            date = timezone.localtime(assignment.deadline).date()
            if start_date <= date <= end_date:
                events.append({
                    'source': 'OFFICIAL',
                    'category': 'ASSIGNMENT',
                    'title': assignment.title,
                    'date': date.isoformat(),
                    'start_time': timezone.localtime(assignment.deadline).time().isoformat(),
                    'end_time': None,
                    'course_id': assignment.course_id,
                    'location': None,
                })

        for exam in Examination.objects.filter(course_id__in=course_ids):
            if start_date <= exam.date <= end_date:
                events.append({
                    'source': 'OFFICIAL',
                    'category': exam.examination_type,
                    'title': f"{exam.course.title} {exam.examination_type}",
                    'date': exam.date.isoformat(),
                    'start_time': exam.start_time.isoformat(),
                    'end_time': exam.end_time.isoformat(),
                    'course_id': exam.course_id,
                    'location': exam.location,
                })

        for task in PersonalPlannerTask.objects.filter(student=profile):
            if task.due_date and start_date <= task.due_date <= end_date:
                events.append({
                    'source': 'PERSONAL',
                    'category': task.category,
                    'title': task.title,
                    'date': task.due_date.isoformat(),
                    'start_time': task.due_time.isoformat() if task.due_time else None,
                    'end_time': None,
                    'course_id': None,
                    'location': None,
                })

        events.sort(key=lambda item: (item['date'], item['start_time'] or ''))
        return Response(events)


class StudentAssignmentListView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        course_ids = Enrollment.objects.filter(
            student=request.user.student_profile, status='ENROLLED'
        ).values_list('course_id', flat=True)
        qs = Assignment.objects.filter(course_id__in=course_ids).select_related('course', 'semester')
        course = request.query_params.get('course')
        if course:
            qs = qs.filter(course_id=course)
        return Response([{
            'id': item.id,
            'course_id': item.course_id,
            'course_code': item.course.code,
            'course_title': item.course.title,
            'title': item.title,
            'description': item.description,
            'issue_date': item.issue_date,
            'deadline': item.deadline,
            'max_marks': item.max_marks,
            'instructions': item.instructions,
            'status': item.status,
        } for item in qs])


class StudentExaminationListView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        course_ids = Enrollment.objects.filter(
            student=request.user.student_profile, status='ENROLLED'
        ).values_list('course_id', flat=True)
        qs = Examination.objects.filter(course_id__in=course_ids).select_related('course', 'semester')
        course = request.query_params.get('course')
        if course:
            qs = qs.filter(course_id=course)
        examination_type = request.query_params.get('type')
        if examination_type:
            qs = qs.filter(examination_type=examination_type.upper())
        start = request.query_params.get('start')
        end = request.query_params.get('end')
        if start:
            qs = qs.filter(date__gte=start)
        if end:
            qs = qs.filter(date__lte=end)
        return Response([{
            'id': item.id,
            'course_id': item.course_id,
            'course_code': item.course.code,
            'course_title': item.course.title,
            'examination_type': item.examination_type,
            'date': item.date,
            'start_time': item.start_time,
            'end_time': item.end_time,
            'location': item.location,
            'instructions': item.instructions,
            'status': item.status,
            'semester': item.semester.name if item.semester else None,
        } for item in qs])
