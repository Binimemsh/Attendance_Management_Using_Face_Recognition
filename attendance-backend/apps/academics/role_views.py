import datetime
import csv
from io import StringIO

from django.db import IntegrityError, transaction
from django.db.models import Count, Q
from django.core.paginator import Paginator
from django.utils import timezone
from rest_framework import status
from rest_framework.permissions import IsAuthenticated
from rest_framework.renderers import BaseRenderer, JSONRenderer
from rest_framework.response import Response
from rest_framework.views import APIView

from apps.accounts.permissions import IsDepartmentHeadRole, IsLecturerRole
from apps.accounts.models import (
    StudentProfile, LecturerProfile, User, DepartmentHeadProfile
)
from apps.accounts.serializers import UserProvisionSerializer
from apps.audit.models import audit_log
from apps.attendance.models import AttendanceRecord, AttendanceSession
from .models import (
    Department, Program, Course, Semester, Classroom, ClassSchedule,
    Enrollment, LecturerAssignment, Examination, Assignment,
)


def department_for(request):
    if not hasattr(request.user, 'department_head_profile'):
        return None
    return request.user.department_head_profile.department


def department_students(department):
    return StudentProfile.objects.filter(
        Q(department_record=department)
        | Q(department_record__isnull=True, department=department.name)
    )


def department_lecturers(department):
    return LecturerProfile.objects.filter(
        Q(department_record=department)
        | Q(department_record__isnull=True, department=department.name)
    )


def parse_positive_id(value):
    if isinstance(value, bool) or value is None:
        return None
    try:
        parsed = int(str(value).strip())
    except (TypeError, ValueError):
        return None
    return parsed if parsed > 0 else None


def lecturer_for(request):
    if not hasattr(request.user, 'lecturer_profile'):
        return None
    return request.user.lecturer_profile


def paginated(request, queryset, serializer):
    page = max(int(request.query_params.get('page', 1) or 1), 1)
    page_size = min(max(int(request.query_params.get('page_size', 20) or 20), 1), 100)
    paginator = Paginator(queryset, page_size)
    page_obj = paginator.get_page(page)
    return {
        'count': paginator.count,
        'page': page_obj.number,
        'page_size': page_size,
        'results': [serializer(item) for item in page_obj.object_list],
    }


class DepartmentHeadDashboardView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        today_code = timezone.localdate().strftime('%a').upper()[:3]
        student_profiles = department_students(department)
        lecturer_profiles = department_lecturers(department)
        course_ids = Course.objects.filter(department=department).values_list('id', flat=True)
        schedules = ClassSchedule.objects.filter(course_id__in=course_ids)
        records = AttendanceRecord.objects.filter(course_id__in=course_ids)
        eligible = records.exclude(status='EXCUSED')
        present = eligible.filter(status__in=('PRESENT', 'LATE')).count()
        attendance_rate = round(present * 100 / eligible.count(), 2) if eligible.count() else None
        return Response({
            'department': {'id': department.id, 'name': department.name, 'code': department.code},
            'statistics': {
                'total_students': student_profiles.count(),
                'total_lecturers': lecturer_profiles.count(),
                'total_programs': Program.objects.filter(department=department).count(),
                'total_courses': Course.objects.filter(department=department).count(),
                'active_programs': Program.objects.filter(department=department, status='ACTIVE').count(),
                'active_semesters': Semester.objects.filter(status='ACTIVE').count(),
                'scheduled_classes': schedules.count(),
                'attendance_sessions': AttendanceSession.objects.filter(course__department=department).count(),
                'pending_attendance_reviews': AttendanceSession.objects.filter(
                    course__department=department, is_confirmed=False
                ).count(),
                'today_classes': schedules.filter(day_of_week=today_code).count(),
                'today_attendance_rate': attendance_rate,
                'upcoming_examinations': Examination.objects.filter(
                    course_id__in=course_ids, date__gte=timezone.localdate()
                ).count(),
                'upcoming_assignments': Assignment.objects.filter(
                    course_id__in=course_ids, deadline__gte=timezone.now()
                ).count(),
            },
            'attendance_trend': [],
            'today_schedule': [{
                'id': s.id,
                'course_code': s.course.code,
                'course_title': s.course.title,
                'lecturer': s.lecturer.user.get_full_name() if s.lecturer else None,
                'classroom': str(s.classroom) if s.classroom else None,
                'start_time': s.start_time.isoformat(),
                'end_time': s.end_time.isoformat(),
            } for s in schedules.filter(day_of_week=today_code).select_related(
                'course', 'lecturer__user', 'classroom'
            ).order_by('start_time')],
            'recent_attendance': [{
                'id': r.id,
                'course_code': r.course.code,
                'student': r.student.user.get_full_name() or r.student.student_id,
                'status': r.status,
                'recorded_at': r.recorded_at,
            } for r in records.select_related('course', 'student__user').order_by('-recorded_at')[:10]],
        })


class DepartmentHeadDepartmentView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        head = getattr(department, 'department_heads', None)
        head_profile = head.select_related('user').first() if head is not None else None
        return Response({
            'id': department.id,
            'name': department.name,
            'code': department.code,
            'description': department.description,
            'status': department.status,
            'head': (
                {
                    'id': head_profile.user.id,
                    'name': head_profile.user.get_full_name() or head_profile.user.university_id,
                    'university_id': head_profile.user.university_id,
                } if head_profile else None
            ),
            'programs': [{
                'id': p.id, 'name': p.name, 'code': p.code,
                'degree_level': p.degree_level, 'duration_years': p.duration_years,
                'status': p.status,
            } for p in department.programs.all()],
        })


class DepartmentHeadOptionsView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        lecturers = department_lecturers(department).select_related('user').order_by(
            'user__last_name', 'user__first_name'
        )
        students = department_students(department).select_related(
            'user', 'department_record', 'program'
        ).order_by('user__last_name', 'user__first_name')
        return Response({
            'programs': [{
                'id': item.id, 'name': item.name, 'code': item.code,
            } for item in Program.objects.filter(department=department).order_by('name')],
            'courses': [{
                'id': item.id, 'code': item.code, 'title': item.title,
                'program_id': item.program_id,
                'program': item.program.name if item.program_id else None,
                'status': item.status,
            } for item in Course.objects.filter(department=department).select_related(
                'program'
            ).order_by('code')],
            'lecturers': [{
                'id': item.id,
                'name': item.user.get_full_name() or item.user.university_id,
                'university_id': item.user.university_id,
                'staff_id': item.staff_id,
                'account_active': item.user.is_active,
            } for item in lecturers],
            'students': [{
                'id': item.id,
                'name': item.user.get_full_name() or item.user.university_id,
                'university_id': item.user.university_id,
                'student_id': item.student_id,
                'program_id': item.program_id,
                'program': item.program.name if item.program_id else None,
                'department': (
                    item.department_record.name if item.department_record_id
                    else item.department
                ),
                'status': item.status,
                'account_active': item.user.is_active,
            } for item in students],
            'semesters': [{
                'id': item.id, 'name': item.name, 'academic_year': item.academic_year,
                'status': item.status, 'is_current': item.is_current,
            } for item in Semester.objects.order_by(
                '-is_current', '-academic_year', 'name'
            )],
            'classrooms': [{
                'id': item.id, 'name': item.name, 'building': item.building,
            } for item in Classroom.objects.filter(is_available=True).order_by('building', 'name')],
        })


class DepartmentHeadProgramView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = Program.objects.filter(department=department)
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(Q(name__icontains=search) | Q(code__icontains=search))
        qs = qs.order_by('id')
        def serialize(p):
            return {
            'id': p.id, 'name': p.name, 'code': p.code,
            'degree_level': p.degree_level, 'duration_years': p.duration_years,
            'status': p.status,
            }
        if 'page' in request.query_params or 'page_size' in request.query_params:
            if 'page' in request.query_params or 'page_size' in request.query_params:
                return Response(paginated(request, qs, serialize))
            return Response([serialize(c) for c in qs])
        return Response([serialize(p) for p in qs])

    def post(self, request):
        department = department_for(request)
        data = dict(request.data)
        data['department'] = department.id
        if Program.objects.filter(department=department, code=str(data.get('code', '')).strip().upper()).exists():
            return Response({'code': 'A program with this code already exists.'}, status=400)
        program = Program(
            name=str(data.get('name', '')).strip(),
            code=str(data.get('code', '')).strip().upper(),
            department=department,
            degree_level=str(data.get('degree_level', 'BACHELOR')).upper(),
            duration_years=int(data.get('duration_years', 4)),
            status=str(data.get('status', 'ACTIVE')).upper(),
        )
        if not program.name or not program.code:
            return Response({'detail': 'Name and code are required.'}, status=400)
        program.full_clean()
        program.save()
        audit_log(request.user, 'PROGRAM_CREATED', target=program, metadata={'department': department.code}, request=request)
        return Response({'id': program.id, 'name': program.name, 'code': program.code}, status=201)


class DepartmentHeadStudentView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = department_students(department).select_related(
            'user', 'department_record', 'program'
        )
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                Q(user__first_name__icontains=search)
                | Q(user__last_name__icontains=search)
                | Q(user__university_id__icontains=search)
                | Q(student_id__icontains=search)
            )
        program = request.query_params.get('program')
        if program:
            qs = qs.filter(program_id=program)
        year = request.query_params.get('academic_year')
        if year:
            qs = qs.filter(admission_year=year)
        account_status = request.query_params.get('account_status')
        if account_status:
            if account_status.lower() == 'active':
                qs = qs.filter(user__is_active=True)
            elif account_status.lower() == 'inactive':
                qs = qs.filter(user__is_active=False)
        qs = qs.order_by('id')
        def serialize(p):
            return {
            'id': p.id,
            'university_id': p.user.university_id,
            'name': p.user.get_full_name() or p.user.university_id,
            'student_id': p.student_id,
            'program': p.program.name if p.program else None,
            'program_id': p.program_id,
            'department': p.department_record.name if p.department_record else p.department,
            'admission_year': p.admission_year,
            'status': p.status,
            'email': p.user.email,
            'phone_number': p.user.phone_number,
            'account_active': p.user.is_active,
            }
        if 'page' in request.query_params or 'page_size' in request.query_params:
            return Response(paginated(request, qs, serialize))
        return Response([serialize(p) for p in qs])

    def post(self, request):
        department = department_for(request)
        payload = dict(request.data)
        payload['role'] = 'STUDENT'
        payload['department_id'] = department.id
        if payload.get('program_id'):
            program = Program.objects.filter(pk=payload['program_id'], department=department).first()
            if not program:
                return Response({'program_id': 'Program is invalid or outside this department.'}, status=400)
        serializer = UserProvisionSerializer(data=payload, context={'request': request})
        serializer.is_valid(raise_exception=True)
        user = serializer.save()
        profile = user.student_profile
        if payload.get('program_id'):
            profile.program_id = payload['program_id']
            profile.save(update_fields=['program'])
        audit_log(request.user, 'STUDENT_ACCOUNT_CREATED', target=user,
                  metadata={'department': department.code, 'university_id': user.university_id},
                  request=request)
        return Response({
            'detail': 'Student account created.',
            'id': profile.id,
            'university_id': user.university_id,
            'username': user.username,
            'temporary_password': getattr(user, '_raw_initial_password', None),
            'must_change_password': True,
        }, status=201)


class DepartmentHeadStudentDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get_profile(self, request, pk):
        department = department_for(request)
        return department_students(department).select_related(
            'user', 'department_record', 'program'
        ).filter(pk=pk).first()

    def get(self, request, pk):
        profile = self.get_profile(request, pk)
        if not profile:
            return Response({'detail': 'Student not found.'}, status=404)
        enrollments = Enrollment.objects.filter(
            student=profile, status='ENROLLED'
        ).select_related('course', 'semester')
        records = AttendanceRecord.objects.filter(student=profile)
        eligible = records.exclude(status='EXCUSED').count()
        attended = records.filter(status__in=('PRESENT', 'LATE')).count()
        return Response({
            'id': profile.id,
            'university_id': profile.user.university_id,
            'username': profile.user.username,
            'name': profile.user.get_full_name() or profile.user.university_id,
            'first_name': profile.user.first_name,
            'last_name': profile.user.last_name,
            'email': profile.user.email,
            'phone_number': profile.user.phone_number,
            'student_id': profile.student_id,
            'program': profile.program.name if profile.program else None,
            'program_id': profile.program_id,
            'admission_year': profile.admission_year,
            'status': profile.status,
            'account_active': profile.user.is_active,
            'courses': [{
                'id': enrollment.course_id,
                'code': enrollment.course.code,
                'title': enrollment.course.title,
                'semester': enrollment.semester.name,
                'academic_year': enrollment.academic_year,
            } for enrollment in enrollments],
            'attendance_summary': {
                'eligible_sessions': eligible,
                'attended_sessions': attended,
                'percentage': round(attended * 100 / eligible, 2) if eligible else None,
            },
        })

    def patch(self, request, pk):
        profile = self.get_profile(request, pk)
        if not profile:
            return Response({'detail': 'Student not found.'}, status=404)
        department = department_for(request)
        if 'program_id' in request.data:
            program = Program.objects.filter(
                pk=request.data.get('program_id'), department=department
            ).first()
            if not program:
                return Response({'program_id': 'Program is invalid or outside this department.'}, status=400)
            profile.program = program
        if 'admission_year' in request.data:
            profile.admission_year = int(request.data['admission_year'])
        if 'status' in request.data:
            if request.data['status'] not in dict(StudentProfile.STATUS_CHOICES):
                return Response({'status': 'Invalid student status.'}, status=400)
            profile.status = request.data['status']
        profile.save()
        for field in ('first_name', 'last_name', 'email', 'phone_number'):
            if field in request.data:
                setattr(profile.user, field, request.data[field])
        profile.user.save()
        if 'is_active' in request.data:
            profile.user.is_active = bool(request.data['is_active'])
            profile.user.save(update_fields=['is_active'])
        audit_log(request.user, 'STUDENT_ACCOUNT_UPDATED', target=profile.user,
                  metadata={'department': department.code}, request=request)
        return Response({'detail': 'Student updated.', 'id': profile.id})

    def post(self, request, pk):
        profile = self.get_profile(request, pk)
        if not profile:
            return Response({'detail': 'Student not found.'}, status=404)
        active = request.data.get('is_active')
        if active is not None:
            profile.user.is_active = bool(active)
            profile.user.save(update_fields=['is_active'])
        audit_log(request.user, 'STUDENT_ACCOUNT_STATUS_CHANGED', target=profile.user,
                  metadata={'department': department_for(request).code, 'is_active': profile.user.is_active},
                  request=request)
        return Response({'detail': 'Student account status updated.', 'account_active': profile.user.is_active})


class DepartmentHeadLecturerView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = department_lecturers(department).select_related(
            'user', 'department_record'
        )
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                Q(user__first_name__icontains=search)
                | Q(user__last_name__icontains=search)
                | Q(user__university_id__icontains=search)
                | Q(staff_id__icontains=search)
            )
        qs = qs.order_by('id')
        def serialize(p):
            return {
            'id': p.id,
            'university_id': p.user.university_id,
            'name': p.user.get_full_name() or p.user.university_id,
            'email': p.user.email,
            'designation': p.designation,
            'department': p.department_record.name if p.department_record else p.department,
            'assigned_courses': p.assignments.filter(status='ASSIGNED').count(),
            'account_active': p.user.is_active,
            }
        if 'page' in request.query_params or 'page_size' in request.query_params:
            return Response(paginated(request, qs, serialize))
        return Response([serialize(p) for p in qs])

    def post(self, request):
        department = department_for(request)
        payload = dict(request.data)
        payload['role'] = 'LECTURER'
        payload['department_id'] = department.id
        serializer = UserProvisionSerializer(data=payload, context={'request': request})
        serializer.is_valid(raise_exception=True)
        user = serializer.save()
        profile = user.lecturer_profile
        if request.data.get('designation'):
            profile.designation = str(request.data['designation']).strip()
            profile.save(update_fields=['designation'])
        audit_log(request.user, 'LECTURER_ACCOUNT_CREATED', target=user,
                  metadata={'department': department.code}, request=request)
        return Response({
            'detail': 'Lecturer account created.',
            'id': profile.id,
            'university_id': user.university_id,
            'username': user.username,
            'temporary_password': getattr(user, '_raw_initial_password', None),
            'must_change_password': True,
        }, status=201)


class DepartmentHeadLecturerDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get_profile(self, request, pk):
        department = department_for(request)
        return department_lecturers(department).select_related(
            'user', 'department_record'
        ).filter(pk=pk).first()

    def get(self, request, pk):
        profile = self.get_profile(request, pk)
        if not profile:
            return Response({'detail': 'Lecturer not found.'}, status=404)
        assignments = LecturerAssignment.objects.filter(
            lecturer=profile, status='ASSIGNED'
        ).select_related('course', 'semester')
        return Response({
            'id': profile.id,
            'university_id': profile.user.university_id,
            'username': profile.user.username,
            'name': profile.user.get_full_name() or profile.user.university_id,
            'first_name': profile.user.first_name,
            'last_name': profile.user.last_name,
            'email': profile.user.email,
            'phone_number': profile.user.phone_number,
            'employee_id': profile.staff_id,
            'designation': profile.designation,
            'department': profile.department_record.name if profile.department_record else profile.department,
            'account_active': profile.user.is_active,
            'assignments': [{
                'id': assignment.id,
                'course_id': assignment.course_id,
                'course_code': assignment.course.code,
                'course_title': assignment.course.title,
                'semester': assignment.semester.name,
                'academic_year': assignment.academic_year,
            } for assignment in assignments],
        })

    def patch(self, request, pk):
        profile = self.get_profile(request, pk)
        if not profile:
            return Response({'detail': 'Lecturer not found.'}, status=404)
        for field in ('first_name', 'last_name', 'email', 'phone_number'):
            if field in request.data:
                setattr(profile.user, field, request.data[field])
        profile.user.save()
        if 'designation' in request.data:
            profile.designation = str(request.data['designation']).strip()
            profile.save(update_fields=['designation'])
        if 'is_active' in request.data:
            profile.user.is_active = bool(request.data['is_active'])
            profile.user.save(update_fields=['is_active'])
        audit_log(request.user, 'LECTURER_ACCOUNT_UPDATED', target=profile.user,
                  metadata={'department': department_for(request).code}, request=request)
        return Response({'detail': 'Lecturer updated.', 'id': profile.id})


class DepartmentHeadProgramDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get_program(self, request, pk):
        return Program.objects.filter(pk=pk, department=department_for(request)).first()

    def get(self, request, pk):
        program = self.get_program(request, pk)
        if not program:
            return Response({'detail': 'Program not found.'}, status=404)
        students = StudentProfile.objects.filter(program=program).distinct()
        courses = Course.objects.filter(program=program)
        return Response({
            'id': program.id, 'name': program.name, 'code': program.code,
            'degree_level': program.degree_level, 'duration_years': program.duration_years,
            'status': program.status,
            'student_count': students.count(),
            'courses': [{
                'id': course.id, 'code': course.code, 'title': course.title,
                'credit_hours': course.credit_hours, 'status': course.status,
            } for course in courses],
        })

    def patch(self, request, pk):
        program = self.get_program(request, pk)
        if not program:
            return Response({'detail': 'Program not found.'}, status=404)
        for field in ('name', 'code', 'degree_level', 'duration_years', 'status'):
            if field in request.data:
                value = request.data[field]
                if field == 'code':
                    value = str(value).strip().upper()
                    if Program.objects.filter(code=value).exclude(pk=program.pk).exists():
                        return Response({'code': 'Program code already exists.'}, status=400)
                setattr(program, field, value)
        try:
            program.full_clean()
            program.save()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'PROGRAM_UPDATED', target=program,
                  metadata={'department': department_for(request).code}, request=request)
        return Response({'detail': 'Program updated.', 'id': program.id})


class DepartmentHeadCourseView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = Course.objects.filter(department=department).select_related('program')
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(Q(code__icontains=search) | Q(title__icontains=search))
        qs = qs.order_by('id')
        def serialize(c):
            return {
            'id': c.id, 'code': c.code, 'title': c.title,
            'credit_hours': c.credit_hours, 'description': c.description,
            'program': c.program.name if c.program else None,
            'program_id': c.program_id,
            'status': c.status,
            }
        return Response(paginated(request, qs, serialize))

    def post(self, request):
        department = department_for(request)
        program_id = request.data.get('program')
        if program_id not in (None, ''):
            program_id = str(program_id).strip()
            if not program_id.isdecimal():
                return Response(
                    {'program': 'Choose a valid program from this department.'},
                    status=400,
                )
            program_id = int(program_id)
            program = Program.objects.filter(pk=program_id, department=department).first()
            if not program:
                return Response(
                    {'program': 'Program is invalid or outside this department.'},
                    status=400,
                )
        else:
            program = None

        try:
            credit_hours = int(request.data.get('credit_hours', 3))
        except (TypeError, ValueError):
            return Response({'credit_hours': 'A valid integer is required.'}, status=400)

        course = Course(
            code=str(request.data.get('code', '')).strip().upper(),
            title=str(request.data.get('title', '')).strip(),
            credit_hours=credit_hours,
            department=department,
            program=program,
            description=str(request.data.get('description', '')).strip(),
            status=str(request.data.get('status', 'ACTIVE')).upper(),
        )
        if not course.code or not course.title:
            return Response({'detail': 'Course code and title are required.'}, status=400)
        try:
            course.full_clean()
            course.save()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'COURSE_CREATED', target=course, metadata={'department': department.code}, request=request)
        return Response({'id': course.id, 'code': course.code, 'title': course.title}, status=201)


class DepartmentHeadCourseDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get_course(self, request, pk):
        return Course.objects.select_related('program', 'department').filter(
            pk=pk, department=department_for(request)
        ).first()

    def get(self, request, pk):
        course = self.get_course(request, pk)
        if not course:
            return Response({'detail': 'Course not found.'}, status=404)
        assignments = LecturerAssignment.objects.filter(
            course=course, status='ASSIGNED'
        ).select_related('lecturer__user', 'semester')
        enrollments = Enrollment.objects.filter(course=course, status='ENROLLED').select_related(
            'student__user', 'semester'
        )
        records = AttendanceRecord.objects.filter(course=course)
        eligible = records.exclude(status='EXCUSED').count()
        attended = records.filter(status__in=('PRESENT', 'LATE')).count()
        return Response({
            'id': course.id, 'code': course.code, 'title': course.title,
            'credit_hours': course.credit_hours, 'description': course.description,
            'program': course.program.name if course.program else None,
            'program_id': course.program_id, 'status': course.status,
            'lecturers': [{
                'id': assignment.lecturer_id,
                'name': assignment.lecturer.user.get_full_name() or assignment.lecturer.user.university_id,
                'semester': assignment.semester.name,
            } for assignment in assignments],
            'students': [{
                'id': enrollment.student_id,
                'student_id': enrollment.student.student_id,
                'name': enrollment.student.user.get_full_name() or enrollment.student.user.university_id,
            } for enrollment in enrollments],
            'attendance_percentage': round(attended * 100 / eligible, 2) if eligible else None,
        })

    def patch(self, request, pk):
        course = self.get_course(request, pk)
        if not course:
            return Response({'detail': 'Course not found.'}, status=404)
        department = department_for(request)
        if 'program' in request.data:
            program_id = request.data.get('program')
            if program_id not in (None, ''):
                program_id = str(program_id).strip()
                if not program_id.isdecimal():
                    return Response(
                        {'program': 'Choose a valid program from this department.'},
                        status=400,
                    )
                program = Program.objects.filter(
                    pk=int(program_id), department=department
                ).first()
                if not program:
                    return Response(
                        {'program': 'Program is invalid or outside this department.'},
                        status=400,
                    )
            else:
                program = None
            course.program = program
        for field in ('code', 'title', 'credit_hours', 'description', 'status'):
            if field in request.data:
                value = request.data[field]
                if field == 'code':
                    value = str(value).strip().upper()
                    if Course.objects.filter(code=value).exclude(pk=course.pk).exists():
                        return Response({'code': 'Course code already exists.'}, status=400)
                setattr(course, field, value)
        try:
            course.full_clean()
            course.save()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'COURSE_UPDATED', target=course,
                  metadata={'department': department.code}, request=request)
        return Response({'detail': 'Course updated.', 'id': course.id})


class DepartmentHeadScheduleView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = ClassSchedule.objects.filter(course__department=department).select_related(
            'course', 'lecturer__user', 'classroom', 'semester'
        )
        day = request.query_params.get('day')
        if day:
            qs = qs.filter(day_of_week=day.upper())
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                Q(course__code__icontains=search)
                | Q(course__title__icontains=search)
                | Q(lecturer__user__first_name__icontains=search)
                | Q(lecturer__user__last_name__icontains=search)
            )
        qs = qs.order_by('day_of_week', 'start_time')
        def serialize(s):
            return {
            'id': s.id, 'course': s.course_id, 'course_code': s.course.code,
            'course_title': s.course.title, 'lecturer': s.lecturer_id,
            'lecturer_name': s.lecturer.user.get_full_name() if s.lecturer else None,
            'classroom': s.classroom_id,
            'classroom_name': str(s.classroom) if s.classroom else None,
            'semester': s.semester_id, 'academic_year': s.academic_year,
            'day_of_week': s.day_of_week, 'start_time': s.start_time.isoformat(),
            'end_time': s.end_time.isoformat(),
            }
        if 'page' in request.query_params or 'page_size' in request.query_params:
            return Response(paginated(request, qs, serialize))
        return Response([serialize(s) for s in qs])

    def post(self, request):
        department = department_for(request)
        course_id = parse_positive_id(request.data.get('course'))
        lecturer_id = parse_positive_id(request.data.get('lecturer'))
        classroom_id = parse_positive_id(request.data.get('classroom'))
        semester_id = parse_positive_id(request.data.get('semester'))
        if None in (course_id, lecturer_id, classroom_id, semester_id):
            return Response({
                'detail': 'Select a valid course, lecturer, classroom and semester.'
            }, status=400)

        course = Course.objects.filter(pk=course_id, department=department).first()
        lecturer = department_lecturers(department).filter(
            pk=lecturer_id
        ).first()
        classroom = Classroom.objects.filter(pk=classroom_id).first()
        semester = Semester.objects.filter(pk=semester_id).first()
        if not course or not lecturer or not classroom or not semester:
            return Response({'detail': 'Course, lecturer, classroom and semester are required.'}, status=400)
        if not LecturerAssignment.objects.filter(
            lecturer=lecturer, course=course, semester=semester, status='ASSIGNED'
        ).exists():
            return Response({'lecturer': 'Lecturer is not assigned to this course.'}, status=400)
        schedule = ClassSchedule(
            course=course, lecturer=lecturer, classroom=classroom, semester=semester,
            academic_year=str(request.data.get('academic_year', semester.academic_year)),
            day_of_week=str(request.data.get('day_of_week', '')).upper(),
            start_time=request.data.get('start_time'),
            end_time=request.data.get('end_time'),
        )
        try:
            schedule.full_clean()
            schedule.save()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'SCHEDULE_CREATED', target=schedule, metadata={'course': course.code}, request=request)
        return Response({'id': schedule.id, 'course_code': course.code}, status=201)


class DepartmentHeadScheduleDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get_schedule(self, request, pk):
        return ClassSchedule.objects.select_related(
            'course', 'lecturer__user', 'classroom', 'semester'
        ).filter(pk=pk, course__department=department_for(request)).first()

    def patch(self, request, pk):
        schedule = self.get_schedule(request, pk)
        if not schedule:
            return Response({'detail': 'Schedule not found.'}, status=404)
        department = department_for(request)
        if 'course' in request.data:
            course_id = parse_positive_id(request.data['course'])
            if course_id is None:
                return Response({'course': 'Select a valid course.'}, status=400)
            course = Course.objects.filter(pk=course_id, department=department).first()
            if not course:
                return Response({'course': 'Course is invalid or outside this department.'}, status=400)
            schedule.course = course
        if 'lecturer' in request.data:
            lecturer_id = parse_positive_id(request.data['lecturer'])
            if lecturer_id is None:
                return Response({'lecturer': 'Select a valid lecturer.'}, status=400)
            lecturer = department_lecturers(department).filter(
                pk=lecturer_id
            ).first()
            if not lecturer:
                return Response({'lecturer': 'Lecturer is invalid or outside this department.'}, status=400)
            schedule.lecturer = lecturer
        if 'classroom' in request.data:
            classroom_id = parse_positive_id(request.data['classroom'])
            if classroom_id is None:
                return Response({'classroom': 'Select a valid classroom.'}, status=400)
            classroom = Classroom.objects.filter(pk=classroom_id).first()
            if not classroom:
                return Response({'classroom': 'Classroom not found.'}, status=400)
            schedule.classroom = classroom
        if 'semester' in request.data:
            semester_id = parse_positive_id(request.data['semester'])
            if semester_id is None:
                return Response({'semester': 'Select a valid semester.'}, status=400)
            semester = Semester.objects.filter(pk=semester_id).first()
            if not semester:
                return Response({'semester': 'Semester not found.'}, status=400)
            schedule.semester = semester
        for field in ('academic_year', 'day_of_week', 'start_time', 'end_time'):
            if field in request.data:
                setattr(schedule, field, request.data[field])
        if not LecturerAssignment.objects.filter(
            lecturer=schedule.lecturer,
            course=schedule.course,
            semester=schedule.semester,
            status='ASSIGNED',
        ).exists():
            return Response({
                'lecturer': 'Lecturer is not assigned to this course for the selected semester.'
            }, status=400)
        try:
            schedule.full_clean()
            schedule.save()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'SCHEDULE_UPDATED', target=schedule,
                  metadata={'department': department.code}, request=request)
        return Response({'detail': 'Schedule updated.', 'id': schedule.id})

    def delete(self, request, pk):
        schedule = self.get_schedule(request, pk)
        if not schedule:
            return Response({'detail': 'Schedule not found.'}, status=404)
        schedule.delete()
        audit_log(request.user, 'SCHEDULE_DELETED', target=schedule,
                  metadata={'department': department_for(request).code}, request=request)
        return Response({'detail': 'Schedule deleted.'}, status=200)


class DepartmentHeadAssignmentView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        qs = LecturerAssignment.objects.select_related(
            'lecturer__user', 'course', 'semester'
        ).filter(
            course__department=department,
            lecturer__in=department_lecturers(department),
            status='ASSIGNED',
        )
        lecturer = request.query_params.get('lecturer')
        course = request.query_params.get('course')
        semester = request.query_params.get('semester')
        search = request.query_params.get('search', '').strip()
        if lecturer:
            lecturer_id = parse_positive_id(lecturer)
            if lecturer_id is None:
                return Response({'lecturer': 'Use a valid lecturer filter.'}, status=400)
            qs = qs.filter(lecturer_id=lecturer_id)
        if course:
            course_id = parse_positive_id(course)
            if course_id is None:
                return Response({'course': 'Use a valid course filter.'}, status=400)
            qs = qs.filter(course_id=course_id)
        if semester:
            semester_id = parse_positive_id(semester)
            if semester_id is None:
                return Response({'semester': 'Use a valid semester filter.'}, status=400)
            qs = qs.filter(semester_id=semester_id)
        if search:
            qs = qs.filter(
                Q(lecturer__user__first_name__icontains=search)
                | Q(lecturer__user__last_name__icontains=search)
                | Q(lecturer__user__university_id__icontains=search)
                | Q(lecturer__staff_id__icontains=search)
                | Q(course__code__icontains=search)
                | Q(course__title__icontains=search)
                | Q(semester__name__icontains=search)
                | Q(semester__academic_year__icontains=search)
            )
        return Response(paginated(request, qs, lambda a: {
            'id': a.id,
            'lecturer_id': a.lecturer_id,
            'lecturer_name': a.lecturer.user.get_full_name() or a.lecturer.user.university_id,
            'lecturer_university_id': a.lecturer.user.university_id,
            'course_id': a.course_id,
            'course_code': a.course.code,
            'course_title': a.course.title,
            'semester': a.semester.name,
            'semester_label': str(a.semester),
            'semester_id': a.semester_id,
            'academic_year': a.academic_year,
            'status': a.status,
        }))

    def post(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        lecturer_id = parse_positive_id(request.data.get('lecturer'))
        course_id = parse_positive_id(request.data.get('course'))
        semester_id = parse_positive_id(request.data.get('semester'))
        if lecturer_id is None or course_id is None or semester_id is None:
            return Response({
                'detail': 'Select a lecturer, course and semester from the available choices.'
            }, status=400)
        lecturer = department_lecturers(department).select_related('user').filter(
            pk=lecturer_id, user__is_active=True
        ).first()
        course = Course.objects.filter(
            pk=course_id, department=department, status='ACTIVE'
        ).first()
        semester = Semester.objects.filter(
            pk=semester_id, status__in=('ACTIVE', 'UPCOMING')
        ).first()
        if not lecturer or not course or not semester:
            return Response({
                'detail': 'Choose an active department lecturer, course and available semester.'
            }, status=400)
        academic_year = str(request.data.get(
            'academic_year', semester.academic_year
        )).strip()
        if academic_year != semester.academic_year:
            return Response(
                {'academic_year': 'Academic year must match the selected semester.'},
                status=400,
            )
        try:
            with transaction.atomic():
                existing = LecturerAssignment.objects.select_for_update().filter(
                    lecturer=lecturer, course=course, semester=semester
                ).first()
                if existing:
                    if existing.status == 'ASSIGNED':
                        return Response({'detail': 'Lecturer is already assigned.'}, status=400)
                    existing.status = 'ASSIGNED'
                    existing.academic_year = academic_year
                    existing.save(update_fields=['status', 'academic_year', 'updated_at'])
                    assignment = existing
                else:
                    assignment = LecturerAssignment.objects.create(
                        lecturer=lecturer,
                        course=course,
                        semester=semester,
                        academic_year=academic_year,
                    )
        except IntegrityError:
            return Response({'detail': 'Lecturer is already assigned.'}, status=400)
        audit_log(request.user, 'LECTURER_ASSIGNED', target=assignment,
                  metadata={'department': department.code, 'course': course.code}, request=request)
        return Response({'detail': 'Lecturer assigned.', 'id': assignment.id}, status=201)


class DepartmentHeadAssignmentDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def delete(self, request, pk):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        assignment = LecturerAssignment.objects.select_related('course', 'lecturer').filter(
            pk=pk,
            course__department=department,
            lecturer__in=department_lecturers(department),
        ).first()
        if not assignment:
            return Response({'detail': 'Assignment not found.'}, status=404)
        assignment.status = 'REMOVED'
        assignment.save(update_fields=['status'])
        audit_log(request.user, 'LECTURER_ASSIGNMENT_REMOVED', target=assignment,
                  metadata={'department': department.code, 'course': assignment.course.code}, request=request)
        return Response({'detail': 'Lecturer assignment removed.'})


class DepartmentHeadEnrollmentView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        qs = Enrollment.objects.select_related(
            'student__user', 'student__program', 'course', 'semester'
        ).filter(
            student__in=department_students(department),
            course__department=department,
        )
        student = request.query_params.get('student')
        course = request.query_params.get('course')
        semester = request.query_params.get('semester')
        status_filter = request.query_params.get('status')
        search = request.query_params.get('search', '').strip()
        if student:
            student_id = parse_positive_id(student)
            if student_id is None:
                return Response({'student': 'Use a valid student filter.'}, status=400)
            qs = qs.filter(student_id=student_id)
        if course:
            course_id = parse_positive_id(course)
            if course_id is None:
                return Response({'course': 'Use a valid course filter.'}, status=400)
            qs = qs.filter(course_id=course_id)
        if semester:
            semester_id = parse_positive_id(semester)
            if semester_id is None:
                return Response({'semester': 'Use a valid semester filter.'}, status=400)
            qs = qs.filter(semester_id=semester_id)
        if status_filter:
            qs = qs.filter(status=status_filter.upper())
        if search:
            qs = qs.filter(
                Q(student__user__first_name__icontains=search)
                | Q(student__user__last_name__icontains=search)
                | Q(student__user__university_id__icontains=search)
                | Q(student__student_id__icontains=search)
                | Q(course__code__icontains=search)
                | Q(course__title__icontains=search)
                | Q(semester__name__icontains=search)
                | Q(semester__academic_year__icontains=search)
            )
        qs = qs.order_by('-date_enrolled', 'course__code')
        return Response(paginated(request, qs, lambda enrollment: {
            'id': enrollment.id,
            'student_id': enrollment.student_id,
            'student_name': (
                enrollment.student.user.get_full_name()
                or enrollment.student.user.university_id
            ),
            'student_university_id': enrollment.student.user.university_id,
            'student_code': enrollment.student.student_id,
            'program': (
                enrollment.student.program.name
                if enrollment.student.program_id else None
            ),
            'course_id': enrollment.course_id,
            'course_code': enrollment.course.code,
            'course_title': enrollment.course.title,
            'semester_id': enrollment.semester_id,
            'semester_label': str(enrollment.semester),
            'academic_year': enrollment.academic_year,
            'status': enrollment.status,
            'date_enrolled': enrollment.date_enrolled.isoformat(),
        }))

    def post(self, request):
        department = department_for(request)
        if not department:
            return Response({'detail': 'Department profile is missing.'}, status=404)
        student_id = parse_positive_id(request.data.get('student'))
        course_id = parse_positive_id(request.data.get('course'))
        semester_id = parse_positive_id(request.data.get('semester'))
        if student_id is None or course_id is None or semester_id is None:
            return Response({
                'detail': 'Select a student, course and semester from the available choices.'
            }, status=400)
        student = department_students(department).select_related(
            'user', 'program'
        ).filter(
            pk=student_id,
            status='ACTIVE',
            user__is_active=True,
        ).first()
        if not student:
            return Response(
                {'student': 'Choose an active student from this department.'},
                status=400,
            )
        course = Course.objects.select_related('program').filter(
            pk=course_id,
            department=department,
            status='ACTIVE',
        ).first()
        if not course:
            return Response(
                {'course': 'Choose an active course from this department.'},
                status=400,
            )
        if course.program_id and course.program.department_id != department.id:
            return Response(
                {'course': 'Course program is outside this department.'},
                status=400,
            )
        if course.program_id and course.program_id != student.program_id:
            return Response(
                {'course': 'The selected course is not part of this student\'s program.'},
                status=400,
            )
        semester = Semester.objects.filter(
            pk=semester_id,
            status__in=('ACTIVE', 'UPCOMING'),
        ).first()
        if not semester:
            return Response(
                {'semester': 'Choose an active or upcoming semester.'},
                status=400,
            )
        supplied_year = request.data.get('academic_year')
        if supplied_year not in (None, '') and str(supplied_year).strip() != semester.academic_year:
            return Response(
                {'academic_year': 'Academic year must match the selected semester.'},
                status=400,
            )
        if Enrollment.objects.filter(
            student=student, course=course, semester=semester
        ).exists():
            return Response(
                {'detail': 'Student is already enrolled in this course for the selected semester.'},
                status=400,
            )
        try:
            with transaction.atomic():
                enrollment = Enrollment.objects.create(
                    student=student,
                    course=course,
                    semester=semester,
                    academic_year=semester.academic_year,
                )
        except IntegrityError:
            return Response(
                {'detail': 'Student is already enrolled in this course for the selected semester.'},
                status=400,
            )
        audit_log(
            request.user,
            'STUDENT_ENROLLED',
            target=enrollment,
            metadata={
                'department': department.code,
                'student': student.student_id,
                'course': course.code,
            },
            request=request,
        )
        return Response({
            'id': enrollment.id,
            'detail': 'Student enrolled successfully.',
        }, status=201)


class DepartmentHeadAttendanceView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        qs = AttendanceRecord.objects.filter(course__department=department).select_related(
            'student__user', 'course', 'session'
        )
        course_filter = request.query_params.get('course')
        status_filter = request.query_params.get('status')
        lecturer = request.query_params.get('lecturer')
        program = request.query_params.get('program')
        date = request.query_params.get('date')
        start = request.query_params.get('start')
        end = request.query_params.get('end')
        if course_filter:
            qs = qs.filter(course_id=course_filter)
        if status_filter:
            qs = qs.filter(status=status_filter.upper())
        if lecturer:
            qs = qs.filter(session__lecturer_id=lecturer)
        if program:
            qs = qs.filter(course__program_id=program)
        if date:
            qs = qs.filter(recorded_at__date=date)
        if start:
            qs = qs.filter(recorded_at__date__gte=start)
        if end:
            qs = qs.filter(recorded_at__date__lte=end)
        def serialize(r):
            return {
            'id': r.id,
            'student_id': r.student.user.university_id,
            'student_name': r.student.user.get_full_name() or r.student.student_id,
            'course_code': r.course.code,
            'course_title': r.course.title,
            'session_id': r.session_id,
            'lecturer_id': r.session.lecturer_id,
            'status': r.status,
            'recording_method': r.recording_method,
            'is_confirmed': r.is_confirmed,
            'recorded_at': r.recorded_at,
            }
        qs = qs.order_by('-recorded_at')
        if 'page' in request.query_params or 'page_size' in request.query_params:
            return Response(paginated(request, qs, serialize))
        return Response([serialize(r) for r in qs[:500]])


class DepartmentHeadAttendanceSessionsView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        department = department_for(request)
        sessions = AttendanceSession.objects.filter(
            course__department=department
        ).select_related('course', 'lecturer__user').prefetch_related('attendance_records')
        course = request.query_params.get('course')
        program = request.query_params.get('program')
        lecturer = request.query_params.get('lecturer')
        status_filter = request.query_params.get('status')
        start = request.query_params.get('start')
        end = request.query_params.get('end')
        if course:
            sessions = sessions.filter(course_id=course)
        if program:
            sessions = sessions.filter(course__program_id=program)
        if lecturer:
            sessions = sessions.filter(lecturer_id=lecturer)
        if status_filter:
            sessions = sessions.filter(attendance_records__status=status_filter.upper())
        if start:
            sessions = sessions.filter(date__date__gte=start)
        if end:
            sessions = sessions.filter(date__date__lte=end)
        sessions = sessions.distinct().order_by('-date')

        def serialize(session):
            counts = {name: 0 for name in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')}
            for record in session.attendance_records.all():
                if record.status in counts:
                    counts[record.status] += 1
            eligible = counts['PRESENT'] + counts['ABSENT'] + counts['LATE']
            attended = counts['PRESENT'] + counts['LATE']
            return {
                'session_id': session.id,
                'course_id': session.course_id,
                'course_code': session.course.code,
                'course_title': session.course.title,
                'lecturer_id': session.lecturer_id,
                'lecturer': (
                    session.lecturer.user.get_full_name()
                    if session.lecturer else None
                ),
                'date': session.date,
                'status': 'CONFIRMED' if session.is_confirmed else 'PENDING',
                'summary': counts,
                'attendance_percentage': (
                    round(attended * 100 / eligible, 2) if eligible else None
                ),
            }

        return Response(paginated(request, sessions, serialize))


class DepartmentHeadAttendanceDetailView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request, session_id):
        department = department_for(request)
        session = AttendanceSession.objects.select_related(
            'course', 'lecturer__user', 'semester'
        ).filter(pk=session_id, course__department=department).first()
        if not session:
            return Response({'detail': 'Attendance session not found.'}, status=404)
        records = session.attendance_records.select_related('student__user').all()
        summary = {
            status_name: records.filter(status=status_name).count()
            for status_name in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')
        }
        eligible = summary['PRESENT'] + summary['ABSENT'] + summary['LATE']
        return Response({
            'id': session.id,
            'course_id': session.course_id,
            'course_code': session.course.code,
            'course_title': session.course.title,
            'lecturer': session.lecturer.user.get_full_name() if session.lecturer else None,
            'semester': session.semester.name if session.semester else None,
            'date': session.date,
            'is_confirmed': session.is_confirmed,
            'recognition_status': session.recognition_status,
            'summary': summary,
            'attendance_percentage': (
                round((summary['PRESENT'] + summary['LATE']) * 100 / eligible, 2)
                if eligible else None
            ),
            'students': [{
                'id': record.id,
                'student_id': record.student.student_id,
                'university_id': record.student.user.university_id,
                'name': record.student.user.get_full_name() or record.student.student_id,
                'status': record.status,
                'recording_method': record.recording_method,
                'is_confirmed': record.is_confirmed,
            } for record in records],
        })


class DepartmentHeadActivityView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]

    def get(self, request):
        from apps.audit.models import AuditLog
        department = department_for(request)
        qs = AuditLog.objects.select_related('actor').filter(
            Q(metadata__department=department.code)
            | Q(metadata__university_id__in=StudentProfile.objects.filter(
                Q(department_record=department)
                | Q(department_record__isnull=True, department=department.name)
            ).values_list('user__university_id', flat=True))
        ).order_by('-timestamp')
        action = request.query_params.get('action')
        if action:
            qs = qs.filter(action__icontains=action)
        def serialize(item):
            return {
                'id': item.id,
                'action': item.action,
                'description': item.target_repr or item.action.replace('_', ' ').title(),
                'performed_by': (
                    item.actor.get_full_name() or item.actor.university_id
                    if item.actor else 'System'
                ),
                'timestamp': item.timestamp,
                'metadata': item.metadata,
            }
        return Response(paginated(request, qs, serialize))


class DepartmentHeadCSVRenderer(BaseRenderer):
    media_type = 'text/csv'
    format = 'csv'
    charset = 'utf-8'

    def render(self, data, accepted_media_type=None, renderer_context=None):
        return data if isinstance(data, bytes) else str(data or '').encode(self.charset)


class DepartmentHeadReportView(APIView):
    permission_classes = [IsAuthenticated, IsDepartmentHeadRole]
    renderer_classes = [JSONRenderer, DepartmentHeadCSVRenderer]

    def get(self, request):
        department = department_for(request)
        course_ids = Course.objects.filter(department=department).values_list('id', flat=True)
        records = AttendanceRecord.objects.filter(course_id__in=course_ids)
        course_filter = request.query_params.get('course')
        program = request.query_params.get('program')
        semester = request.query_params.get('semester')
        start = request.query_params.get('start')
        end = request.query_params.get('end')
        if course_filter:
            records = records.filter(course_id=course_filter)
            course_ids = course_ids.filter(pk=course_filter)
        if program:
            records = records.filter(course__program_id=program)
            course_ids = course_ids.filter(program_id=program)
        if semester:
            records = records.filter(session__semester_id=semester)
        if start:
            records = records.filter(recorded_at__date__gte=start)
        if end:
            records = records.filter(recorded_at__date__lte=end)
        generated_at = timezone.now()
        course_queryset = Course.objects.filter(
            department=department, id__in=course_ids
        ).select_related('program')
        if request.query_params.get('format') == 'csv':
            program_label = (
                Program.objects.filter(pk=program, department=department)
                .values_list('name', flat=True).first()
                if program else 'All'
            )
            course_item = (
                Course.objects.filter(pk=course_filter, department=department)
                .values_list('code', 'title').first()
                if course_filter else None
            )
            semester_label = (
                Semester.objects.filter(pk=semester)
                .values_list('name', flat=True).first()
                if semester else 'All'
            )
            filters = [
                ('Start date', start or 'All'),
                ('End date', end or 'All'),
                ('Program', program_label or 'All'),
                ('Course', f'{course_item[0]} - {course_item[1]}' if course_item else 'All'),
                ('Semester', semester_label or 'All'),
            ]
            output = StringIO()
            writer = csv.writer(output)
            writer.writerow(['Department attendance report'])
            writer.writerow(['Department', department.name])
            writer.writerow(['Generated', generated_at.isoformat()])
            writer.writerow(['Filters'])
            writer.writerows(filters)
            writer.writerow([])
            writer.writerow([
                'Student ID', 'Student name', 'Course code', 'Course title',
                'Session date', 'Attendance status', 'Recording method',
                'Confirmed', 'Recorded at',
            ])
            for record in records.select_related(
                'student__user', 'course', 'session'
            ).order_by('course__code', 'student__user__last_name', 'recorded_at'):
                writer.writerow([
                    record.student.user.university_id,
                    record.student.user.get_full_name(),
                    record.course.code,
                    record.course.title,
                    record.session.date.isoformat(),
                    record.status,
                    record.recording_method,
                    record.is_confirmed,
                    record.recorded_at.isoformat(),
                ])
            from django.http import HttpResponse
            response = HttpResponse(output.getvalue(), content_type='text/csv; charset=utf-8')
            response['Content-Disposition'] = 'attachment; filename="department-attendance-report.csv"'
            return response
        course_summary = []
        for course_item in course_queryset:
            course_records = records.filter(course=course_item)
            eligible = course_records.exclude(status='EXCUSED').count()
            attended = course_records.filter(status__in=('PRESENT', 'LATE')).count()
            course_summary.append({
                'course_id': course_item.id,
                'course_code': course_item.code,
                'course_title': course_item.title,
                'attendance_percentage': round(attended * 100 / eligible, 2) if eligible else None,
            })
        enrollment_count = department_students(department).count()
        enrollment_by_program = []
        for item in Program.objects.filter(department=department).annotate(
            enrollment_count=Count('student_profiles', distinct=True)
        ).values('id', 'name', 'code', 'enrollment_count'):
            enrollment_by_program.append(item)
        lecturer_workload = []
        for assignment in LecturerAssignment.objects.filter(
            course__department=department, status='ASSIGNED'
        ).values('lecturer_id', 'lecturer__user__first_name',
                 'lecturer__user__last_name', 'lecturer__user__university_id').annotate(
            assigned_courses=Count('course', distinct=True)
        ).order_by('lecturer__user__last_name'):
            lecturer_workload.append({
                'lecturer_id': assignment['lecturer_id'],
                'lecturer': (
                    (assignment['lecturer__user__first_name'] + ' '
                     + assignment['lecturer__user__last_name']).strip()
                    or assignment['lecturer__user__university_id']
                ),
                'assigned_courses': assignment['assigned_courses'],
            })
        attendance_counts = {
            status_name: records.filter(status=status_name).count()
            for status_name in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')
        }
        eligible_count = attendance_counts['PRESENT'] + attendance_counts['ABSENT'] + attendance_counts['LATE']
        student_attendance = []
        for entry in records.values(
            'student_id', 'student__student_id', 'student__user__university_id',
            'student__user__first_name', 'student__user__last_name'
        ).annotate(
            eligible=Count('id', filter=~Q(status='EXCUSED')),
            attended=Count('id', filter=Q(status__in=('PRESENT', 'LATE'))),
        ).order_by('student__user__last_name'):
            student_attendance.append({
                'student_id': entry['student__user__university_id'] or entry['student__student_id'],
                'student': (
                    (entry['student__user__first_name'] + ' '
                     + entry['student__user__last_name']).strip()
                ),
                'eligible_sessions': entry['eligible'],
                'attended_sessions': entry['attended'],
                'attendance_percentage': (
                    round(entry['attended'] * 100 / entry['eligible'], 2)
                    if entry['eligible'] else None
                ),
            })
        return Response({
            'department': department.name,
            'generated_at': generated_at,
            'filters': {
                'start': start, 'end': end, 'program': program,
                'course': course_filter, 'semester': semester,
            },
            'courses': course_summary,
            'student_enrollment_count': enrollment_count,
            'enrollment_by_program': enrollment_by_program,
            'lecturer_assignment_count': LecturerAssignment.objects.filter(
                course__department=department, status='ASSIGNED'
            ).count(),
            'lecturer_workload': lecturer_workload,
            'course_distribution': [
                {
                    'program': program.name,
                    'course_count': program.courses.filter(id__in=course_ids).count(),
                }
                for program in Program.objects.filter(department=department)
            ],
            'attendance_summary': {
                'counts': attendance_counts,
                'eligible_records': eligible_count,
                'attendance_percentage': (
                    round((attendance_counts['PRESENT'] + attendance_counts['LATE'])
                          * 100 / eligible_count, 2)
                    if eligible_count else None
                ),
            },
            'student_attendance': student_attendance,
            'low_attendance_courses': [
                item for item in course_summary
                if item['attendance_percentage'] is not None
                and item['attendance_percentage'] < 75
            ],
        })


class LecturerDashboardView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        if not lecturer:
            return Response({'detail': 'Lecturer profile is missing.'}, status=404)
        assignments = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).select_related('course', 'semester')
        course_ids = assignments.values_list('course_id', flat=True).distinct()
        today_code = timezone.localdate().strftime('%a').upper()[:3]
        schedules = ClassSchedule.objects.filter(lecturer=lecturer)
        sessions = AttendanceSession.objects.filter(lecturer=lecturer)
        records = AttendanceRecord.objects.filter(course_id__in=course_ids)
        eligible = records.exclude(status='EXCUSED')
        attended = eligible.filter(status__in=('PRESENT', 'LATE')).count()
        enrolled = Enrollment.objects.filter(course_id__in=course_ids, status='ENROLLED').count()
        return Response({
            'statistics': {
                'total_assigned_courses': len(set(course_ids)),
                'total_enrolled_students': enrolled,
                'today_classes': schedules.filter(day_of_week=today_code).count(),
                'completed_sessions': sessions.filter(is_confirmed=True).count(),
                'pending_sessions': sessions.filter(is_confirmed=False).count(),
                'average_attendance_rate': round(attended * 100 / eligible.count(), 2) if eligible.count() else None,
                'upcoming_assignments': Assignment.objects.filter(
                    course_id__in=course_ids, deadline__gte=timezone.now()
                ).count(),
                'upcoming_examinations': Examination.objects.filter(
                    course_id__in=course_ids, date__gte=timezone.localdate()
                ).count(),
            },
            'today_schedule': [{
                'id': s.id,
                'course_id': s.course_id,
                'course_code': s.course.code,
                'course_title': s.course.title,
                'classroom': str(s.classroom) if s.classroom else None,
                'start_time': s.start_time.isoformat(),
                'end_time': s.end_time.isoformat(),
            } for s in schedules.filter(day_of_week=today_code).select_related(
                'course', 'classroom'
            ).order_by('start_time')],
            'courses': [{
                'id': c.id, 'code': c.code, 'title': c.title,
                'credit_hours': c.credit_hours,
            } for c in Course.objects.filter(id__in=course_ids)],
        })


class LecturerCoursesView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        assignments = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).select_related('course', 'course__program', 'semester')
        search = request.query_params.get('search', '').strip()
        if search:
            assignments = assignments.filter(
                Q(course__code__icontains=search) | Q(course__title__icontains=search)
            )
        return Response([{
            'id': a.course.id,
            'code': a.course.code,
            'title': a.course.title,
            'credit_hours': a.course.credit_hours,
            'description': a.course.description,
            'program': a.course.program.name if a.course.program else None,
            'semester': a.semester.name,
            'academic_year': a.academic_year,
            'enrolled_students': Enrollment.objects.filter(
                course=a.course, semester=a.semester, status='ENROLLED'
            ).count(),
        } for a in assignments])


class LecturerStudentsView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        course_ids = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).values_list('course_id', flat=True)
        qs = StudentProfile.objects.filter(
            enrollments__course_id__in=course_ids,
            enrollments__status='ENROLLED',
        ).select_related('user', 'program').distinct()
        course = request.query_params.get('course')
        if course:
            if not LecturerAssignment.objects.filter(
                lecturer=lecturer, course_id=course, status='ASSIGNED'
            ).exists():
                return Response({'detail': 'Course is not assigned to this lecturer.'}, status=403)
            qs = qs.filter(enrollments__course_id=course, enrollments__status='ENROLLED').distinct()
        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                Q(user__first_name__icontains=search)
                | Q(user__last_name__icontains=search)
                | Q(user__university_id__icontains=search)
                | Q(student_id__icontains=search)
            )
        return Response([{
            'id': p.id,
            'university_id': p.user.university_id,
            'student_id': p.student_id,
            'name': p.user.get_full_name() or p.user.university_id,
            'program': p.program.name if p.program else None,
        } for p in qs])


class LecturerScheduleView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        qs = ClassSchedule.objects.filter(lecturer=lecturer).select_related(
            'course', 'course__program', 'classroom', 'semester'
        )
        day = request.query_params.get('day')
        if day:
            qs = qs.filter(day_of_week=day.upper())
        course = request.query_params.get('course')
        if course:
            qs = qs.filter(course_id=course)
        return Response([{
            'id': s.id,
            'course_id': s.course_id,
            'course_code': s.course.code,
            'course_title': s.course.title,
            'program': s.course.program.name if s.course.program else None,
            'classroom': str(s.classroom) if s.classroom else None,
            'day_of_week': s.day_of_week,
            'start_time': s.start_time.isoformat(),
            'end_time': s.end_time.isoformat(),
            'semester': s.semester.name,
            'enrolled_students': Enrollment.objects.filter(
                course=s.course, semester=s.semester, status='ENROLLED'
            ).count(),
        } for s in qs.order_by('day_of_week', 'start_time')])


class LecturerAssignmentView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        course_ids = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).values_list('course_id', flat=True)
        qs = Assignment.objects.filter(course_id__in=course_ids).select_related('course', 'semester')
        return Response([{
            'id': a.id, 'course_id': a.course_id, 'course_code': a.course.code,
            'title': a.title, 'description': a.description,
            'issue_date': a.issue_date, 'deadline': a.deadline,
            'max_marks': a.max_marks, 'instructions': a.instructions, 'status': a.status,
        } for a in qs])

    def post(self, request):
        lecturer = lecturer_for(request)
        course = Course.objects.filter(pk=request.data.get('course')).first()
        if not course or not LecturerAssignment.objects.filter(
            lecturer=lecturer, course=course, status='ASSIGNED'
        ).exists():
            return Response({'course': 'Course is not assigned to this lecturer.'}, status=403)
        semester = Semester.objects.filter(pk=request.data.get('semester')).first() if request.data.get('semester') else None
        try:
            assignment = Assignment.objects.create(
                course=course,
                lecturer=lecturer,
                semester=semester,
                title=str(request.data.get('title', '')).strip(),
                description=str(request.data.get('description', '')).strip(),
                issue_date=request.data.get('issue_date'),
                deadline=request.data.get('deadline'),
                max_marks=request.data.get('max_marks'),
                instructions=str(request.data.get('instructions', '')).strip(),
                status=str(request.data.get('status', 'OPEN')).upper(),
            )
            assignment.full_clean()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'ASSIGNMENT_CREATED', target=assignment, metadata={'course': course.code}, request=request)
        return Response({'id': assignment.id, 'title': assignment.title}, status=201)


class LecturerExaminationView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        course_ids = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).values_list('course_id', flat=True)
        qs = Examination.objects.filter(course_id__in=course_ids).select_related('course', 'semester')
        return Response([{
            'id': e.id, 'course_id': e.course_id, 'course_code': e.course.code,
            'examination_type': e.examination_type, 'date': e.date,
            'start_time': e.start_time, 'end_time': e.end_time,
            'location': e.location, 'instructions': e.instructions, 'status': e.status,
        } for e in qs])

    def post(self, request):
        lecturer = lecturer_for(request)
        course = Course.objects.filter(pk=request.data.get('course')).first()
        if not course or not LecturerAssignment.objects.filter(
            lecturer=lecturer, course=course, status='ASSIGNED'
        ).exists():
            return Response({'course': 'Course is not assigned to this lecturer.'}, status=403)
        semester = Semester.objects.filter(pk=request.data.get('semester')).first() if request.data.get('semester') else None
        try:
            examination = Examination.objects.create(
                course=course,
                semester=semester,
                examination_type=str(request.data.get('examination_type', '')).upper(),
                date=request.data.get('date'),
                start_time=request.data.get('start_time'),
                end_time=request.data.get('end_time'),
                location=str(request.data.get('location', '')).strip(),
                instructions=str(request.data.get('instructions', '')).strip(),
                status=str(request.data.get('status', 'SCHEDULED')).upper(),
            )
            examination.full_clean()
        except Exception as exc:
            return Response({'detail': str(exc)}, status=400)
        audit_log(request.user, 'EXAMINATION_CREATED', target=examination, metadata={'course': course.code}, request=request)
        return Response({'id': examination.id, 'course_code': course.code}, status=201)


class LecturerReportView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = lecturer_for(request)
        course_ids = LecturerAssignment.objects.filter(
            lecturer=lecturer, status='ASSIGNED'
        ).values_list('course_id', flat=True)
        courses = []
        for course in Course.objects.filter(id__in=course_ids):
            records = AttendanceRecord.objects.filter(course=course)
            eligible = records.exclude(status='EXCUSED').count()
            attended = records.filter(status__in=('PRESENT', 'LATE')).count()
            courses.append({
                'course_id': course.id,
                'course_code': course.code,
                'course_title': course.title,
                'attendance_percentage': round(attended * 100 / eligible, 2) if eligible else None,
            })
        return Response({
            'lecturer': lecturer.user.get_full_name() or lecturer.user.university_id,
            'generated_at': timezone.now(),
            'courses': courses,
        })
