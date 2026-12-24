from rest_framework import generics, status
from rest_framework.response import Response
from rest_framework.permissions import IsAuthenticated
from .models import AttendanceSession, AttendancePhoto
from .serializers import AttendanceSessionSerializer, AttendancePhotoSerializer
from apps.academics.models import Course
from apps.accounts.permissions import IsStudentRole, IsLecturerRole
from rest_framework.exceptions import NotFound
from django.utils import timezone
from django.db import transaction
from apps.academics.models import Enrollment
from apps.accounts.models import StudentProfile
from apps.audit.models import audit_log
from .models import AttendanceRecord, AttendanceDispute

class CreateAttendanceSessionView(generics.CreateAPIView):
    serializer_class = AttendanceSessionSerializer
    permission_classes = [IsAuthenticated]

    def perform_create(self, serializer):
        course_id = self.request.data.get('course_id')
        course = Course.objects.get(id=course_id)
        serializer.save(course=course)

class UploadAttendancePhotoView(generics.CreateAPIView):
    serializer_class = AttendancePhotoSerializer
    permission_classes = [IsAuthenticated]

    def perform_create(self, serializer):
        session_id = self.request.data.get('session')
        session = AttendanceSession.objects.get(id=session_id)
        serializer.save(session=session)


class StudentAttendanceSummaryView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        profile = request.user.student_profile
        qs = AttendanceRecord.objects.filter(student=profile).select_related(
            'course', 'session'
        )
        course_id = request.query_params.get('course')
        if course_id:
            enrolled = Enrollment.objects.filter(
                student=profile, course_id=course_id, status='ENROLLED'
            ).exists()
            if not enrolled:
                return Response({'detail': 'Course not found or not enrolled.'}, status=status.HTTP_404_NOT_FOUND)
            qs = qs.filter(course_id=course_id)

        counts = {
            status_name: qs.filter(status=status_name).count()
            for status_name in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')
        }
        eligible = counts['PRESENT'] + counts['ABSENT'] + counts['LATE'] + counts['EXCUSED']
        overall = round(
            ((counts['PRESENT'] + counts['LATE']) / eligible) * 100, 2
        ) if eligible else None

        course_summary = []
        course_ids = qs.values_list('course_id', flat=True).distinct()
        for course in Course.objects.filter(id__in=course_ids):
            records = qs.filter(course=course)
            total = records.exclude(status='EXCUSED').count()
            attended = records.filter(status__in=('PRESENT', 'LATE')).count()
            course_summary.append({
                'course_id': course.id,
                'course_code': course.code,
                'course_title': course.title,
                'total_sessions': total,
                'present': records.filter(status='PRESENT').count(),
                'absent': records.filter(status='ABSENT').count(),
                'late': records.filter(status='LATE').count(),
                'excused': records.filter(status='EXCUSED').count(),
                'attendance_percentage': round((attended / total) * 100, 2) if total else None,
            })

        return Response({
            'total_eligible_sessions': eligible,
            'present_sessions': counts['PRESENT'],
            'absent_sessions': counts['ABSENT'],
            'late_sessions': counts['LATE'],
            'excused_sessions': counts['EXCUSED'],
            'overall_attendance_percentage': overall,
            'calculation_rule': 'PRESENT and LATE count as attended; ABSENT counts as missed; EXCUSED is excluded from the denominator.',
            'courses': course_summary,
        })


class StudentAttendanceListView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        profile = request.user.student_profile
        qs = AttendanceRecord.objects.filter(student=profile).select_related(
            'course', 'session', 'session__lecturer__user'
        )
        course = request.query_params.get('course')
        status_filter = request.query_params.get('status')
        start = request.query_params.get('start')
        end = request.query_params.get('end')
        if course:
            qs = qs.filter(course_id=course)
        if status_filter:
            qs = qs.filter(status=status_filter.upper())
        if start:
            qs = qs.filter(recorded_at__date__gte=start)
        if end:
            qs = qs.filter(recorded_at__date__lte=end)
        return Response([self.serialize(item) for item in qs])

    @staticmethod
    def serialize(item):
        lecturer = item.session.lecturer
        return {
            'id': item.id,
            'course': {
                'id': item.course_id,
                'code': item.course.code,
                'title': item.course.title,
            },
            'date': item.recorded_at,
            'session': {
                'id': item.session_id,
                'title': item.session.title,
                'date': item.session.date,
                'is_confirmed': item.session.is_confirmed,
            },
            'lecturer': (
                f"{lecturer.user.first_name} {lecturer.user.last_name}".strip()
                if lecturer else None
            ),
            'status': item.status,
            'confirmation_status': item.is_confirmed,
            'recording_method': item.recording_method,
        }


class StudentAttendanceDetailView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request, attendance_id):
        item = AttendanceRecord.objects.select_related(
            'course', 'session', 'session__lecturer__user'
        ).filter(pk=attendance_id, student=request.user.student_profile).first()
        if not item:
            return Response({'detail': 'Attendance record not found.'}, status=status.HTTP_404_NOT_FOUND)
        return Response(StudentAttendanceListView.serialize(item))


class StudentCourseAttendanceSummaryView(StudentAttendanceSummaryView):
    def get(self, request, course_id):
        if not Enrollment.objects.filter(
            student=request.user.student_profile,
            course_id=course_id,
            status='ENROLLED'
        ).exists():
            return Response(
                {'detail': 'Course not found or not enrolled.'},
                status=status.HTTP_404_NOT_FOUND
            )
        request.GET = request.GET.copy()
        request.GET['course'] = str(course_id)
        return super().get(request)


class StudentCourseAttendanceHistoryView(StudentAttendanceListView):
    def get(self, request, course_id):
        if not Enrollment.objects.filter(
            student=request.user.student_profile,
            course_id=course_id,
            status='ENROLLED'
        ).exists():
            return Response(
                {'detail': 'Course not found or not enrolled.'},
                status=status.HTTP_404_NOT_FOUND
            )
        request.GET = request.GET.copy()
        request.GET['course'] = str(course_id)
        return super().get(request)


class StudentAttendanceDisputeView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def post(self, request, attendance_id):
        attendance = AttendanceRecord.objects.filter(
            pk=attendance_id, student=request.user.student_profile
        ).first()
        if not attendance:
            return Response({'detail': 'Attendance record not found.'}, status=status.HTTP_404_NOT_FOUND)
        reason = str(request.data.get('reason', '')).strip()
        explanation = str(request.data.get('explanation', '')).strip()
        if not reason or not explanation:
            return Response({
                'reason': 'This field is required.',
                'explanation': 'This field is required.',
            }, status=status.HTTP_400_BAD_REQUEST)
        dispute = AttendanceDispute.objects.create(
            attendance=attendance,
            student=request.user.student_profile,
            reason=reason,
            explanation=explanation,
        )
        audit_log(
            request.user,
            'ATTENDANCE_DISPUTE_SUBMITTED',
            target=dispute,
            metadata={'attendance_id': attendance.id},
            request=request
        )
        return Response({
            'id': dispute.id,
            'attendance': attendance.id,
            'reason': dispute.reason,
            'explanation': dispute.explanation,
            'status': dispute.status,
            'submitted_at': dispute.submitted_at,
        }, status=status.HTTP_201_CREATED)


class StudentAttendanceDisputeListView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        disputes = AttendanceDispute.objects.filter(
            student=request.user.student_profile
        ).select_related('attendance', 'attendance__course')
        return Response([{
            'id': item.id,
            'attendance_id': item.attendance_id,
            'course_id': item.attendance.course_id,
            'course_code': item.attendance.course.code,
            'reason': item.reason,
            'explanation': item.explanation,
            'status': item.status,
            'review_notes': item.review_notes,
            'submitted_at': item.submitted_at,
            'reviewed_at': item.reviewed_at,
        } for item in disputes])


class StudentAttendanceDisputeDetailView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request, dispute_id):
        item = AttendanceDispute.objects.select_related(
            'attendance', 'attendance__course'
        ).filter(pk=dispute_id, student=request.user.student_profile).first()
        if not item:
            return Response({'detail': 'Dispute not found.'}, status=status.HTTP_404_NOT_FOUND)
        return Response({
            'id': item.id,
            'attendance_id': item.attendance_id,
            'course_id': item.attendance.course_id,
            'course_code': item.attendance.course.code,
            'reason': item.reason,
            'explanation': item.explanation,
            'status': item.status,
            'review_notes': item.review_notes,
            'submitted_at': item.submitted_at,
            'reviewed_at': item.reviewed_at,
        })


class LecturerAttendanceSessionView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request):
        lecturer = request.user.lecturer_profile
        qs = AttendanceSession.objects.filter(
            lecturer=lecturer
        ).select_related('course', 'semester', 'schedule').order_by('-date')
        course_id = request.query_params.get('course_id') or request.query_params.get('course')
        if course_id:
            qs = qs.filter(course_id=course_id)
        return Response([{
            'id': s.id,
            'course_id': s.course_id,
            'course_code': s.course.code,
            'course_title': s.course.title,
            'schedule_id': s.schedule_id,
            'title': s.title,
            'date': s.date,
            'is_confirmed': s.is_confirmed,
            'recognition_status': s.recognition_status,
            'record_count': s.attendance_records.count(),
        } for s in qs])

    def post(self, request):
        lecturer = request.user.lecturer_profile
        course = Course.objects.filter(pk=request.data.get('course_id')).first()
        if not course:
            return Response({'course_id': 'Course is required.'}, status=400)
        from apps.academics.models import LecturerAssignment, Semester, ClassSchedule
        assignment = LecturerAssignment.objects.filter(
            lecturer=lecturer, course=course, status='ASSIGNED'
        ).select_related('semester').first()
        if not assignment:
            return Response({'course_id': 'Course is not assigned to this lecturer.'}, status=403)
        schedule_id = request.data.get('schedule_id')
        schedule = ClassSchedule.objects.filter(
            pk=schedule_id, lecturer=lecturer, course=course
        ).first() if schedule_id else None
        if schedule_id and not schedule:
            return Response({'schedule_id': 'Schedule is not valid for this lecturer and course.'}, status=400)
        if schedule and AttendanceSession.objects.filter(schedule=schedule).exists():
            return Response({'detail': 'An attendance session already exists for this scheduled class.'}, status=409)
        session = AttendanceSession.objects.create(
            course=course,
            lecturer=lecturer,
            semester=assignment.semester,
            schedule=schedule,
            academic_year=assignment.academic_year,
            title=str(request.data.get('title', '')).strip(),
        )
        audit_log(
            request.user, 'ATTENDANCE_SESSION_CREATED', target=session,
            metadata={'course': course.code, 'schedule_id': schedule_id or ''},
            request=request
        )
        return Response({
            'id': session.id,
            'course_id': course.id,
            'course_code': course.code,
            'is_confirmed': False,
            'recognition_status': session.recognition_status,
        }, status=201)


class LecturerManualAttendanceView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def post(self, request):
        lecturer = request.user.lecturer_profile
        session = AttendanceSession.objects.select_related('course').filter(
            pk=request.data.get('session_id'), lecturer=lecturer
        ).first()
        if not session:
            return Response({'session_id': 'Attendance session not found.'}, status=404)
        if session.is_confirmed:
            return Response({'detail': 'A confirmed session cannot be changed manually.'}, status=409)
        entries = request.data.get('attendance')
        if not isinstance(entries, list):
            return Response({'attendance': 'Provide a list of student status entries.'}, status=400)
        allowed = {'PRESENT', 'ABSENT', 'LATE', 'EXCUSED'}
        allowed_methods = {'MANUAL', 'FACE_RECOGNITION'}
        created = 0
        updated = 0
        from django.db import transaction
        with transaction.atomic():
            for entry in entries:
                student_id = entry.get('student_id')
                record_status = str(entry.get('status', '')).upper()
                if record_status not in allowed:
                    return Response({'attendance': 'Invalid attendance status.'}, status=400)
                method = str(entry.get('recording_method', 'MANUAL')).upper()
                if method not in allowed_methods:
                    method = 'MANUAL'
                student = StudentProfile.objects.filter(
                    pk=student_id,
                    enrollments__course=session.course,
                    enrollments__status='ENROLLED',
                ).distinct().first()
                if not student:
                    return Response({'attendance': f'Student {student_id} is not enrolled in this course.'}, status=400)
                record, made = AttendanceRecord.objects.update_or_create(
                    student=student,
                    session=session,
                    defaults={
                        'course': session.course,
                        'status': record_status,
                        'recording_method': method,
                    }
                )
                if made:
                    created += 1
                else:
                    updated += 1
        audit_log(
            request.user, 'MANUAL_ATTENDANCE_UPDATED', target=session,
            metadata={'created': created, 'updated': updated}, request=request
        )
        return Response({
            'session_id': session.id,
            'created': created,
            'updated': updated,
        }, status=200)


class LecturerConfirmAttendanceView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def post(self, request, session_id):
        lecturer = request.user.lecturer_profile
        session = AttendanceSession.objects.select_related('course').filter(
            pk=session_id, lecturer=lecturer
        ).first()
        if not session:
            return Response({'detail': 'Attendance session not found.'}, status=404)
        if session.is_confirmed:
            return Response({'detail': 'Attendance session is already confirmed.'}, status=409)
        with transaction.atomic():
            session.is_confirmed = True
            session.recognition_status = (
                'COMPLETED' if session.recognition_status not in ('FAILED', 'NOT_STARTED') else session.recognition_status
            )
            session.save(update_fields=['is_confirmed', 'recognition_status'])
            session.attendance_records.update(is_confirmed=True)
        audit_log(
            request.user, 'ATTENDANCE_CONFIRMED', target=session,
            metadata={'course': session.course.code, 'record_count': session.attendance_records.count()},
            request=request
        )
        return Response({
            'id': session.id,
            'is_confirmed': True,
            'recognition_status': session.recognition_status,
        }, status=200)


class LecturerAttendanceSessionDetailView(generics.GenericAPIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request, session_id):
        lecturer = request.user.lecturer_profile
        session = AttendanceSession.objects.select_related(
            'course', 'semester', 'schedule'
        ).filter(pk=session_id, lecturer=lecturer).first()
        if not session:
            return Response({'detail': 'Attendance session not found.'}, status=status.HTTP_404_NOT_FOUND)

        records_by_student = {
            r.student_id: r
            for r in AttendanceRecord.objects.filter(session=session)
        }
        enrollments = Enrollment.objects.filter(
            course=session.course,
            status='ENROLLED',
        ).select_related('student__user', 'student__face_enrollment').order_by(
            'student__user__last_name', 'student__user__first_name', 'student__student_id'
        )

        students = []
        seen_ids = set()
        counts = {'PRESENT': 0, 'ABSENT': 0, 'LATE': 0, 'EXCUSED': 0, 'UNMARKED': 0}
        for enr in enrollments:
            st = enr.student
            if st.id in seen_ids:
                continue
            seen_ids.add(st.id)
            rec = records_by_student.get(st.id)
            st_status = rec.status if rec else 'UNMARKED'
            counts[st_status] = counts.get(st_status, 0) + 1
            face = getattr(st, 'face_enrollment', None)
            full_name = (
                f"{st.user.first_name} {st.user.last_name}".strip()
                or st.user.university_id
            )
            students.append({
                'student_id': st.id,
                'university_id': st.user.university_id,
                'student_code': st.student_id,
                'full_name': full_name,
                'has_verified_face': bool(face and face.status == 'VERIFIED'),
                'attendance_status': rec.status if rec else None,
                'recording_method': rec.recording_method if rec else None,
                'is_confirmed': rec.is_confirmed if rec else False,
            })

        photos = [{
            'id': p.id,
            'image_url': request.build_absolute_uri(p.image.url) if p.image else None,
            'uploaded_at': p.uploaded_at,
        } for p in session.photos.order_by('uploaded_at')]

        latest_job = session.recognition_jobs.order_by('-created_at').first()
        job_data = None
        if latest_job:
            job_data = {
                'job_id': latest_job.id,
                'provider_job_id': latest_job.provider_job_id,
                'provider': latest_job.provider,
                'status': latest_job.status,
                'results': latest_job.response_payload,
                'error_message': latest_job.error_message if latest_job.status == 'FAILED' else '',
            }

        return Response({
            'id': session.id,
            'course_id': session.course_id,
            'course_code': session.course.code,
            'course_title': session.course.title,
            'title': session.title,
            'date': session.date,
            'semester': str(session.semester) if session.semester else None,
            'academic_year': session.academic_year,
            'schedule_id': session.schedule_id,
            'is_confirmed': session.is_confirmed,
            'recognition_status': session.recognition_status,
            'photos': photos,
            'students': students,
            'summary': {
                'total_enrolled': len(students),
                'present': counts['PRESENT'],
                'absent': counts['ABSENT'],
                'late': counts['LATE'],
                'excused': counts['EXCUSED'],
                'unmarked': counts['UNMARKED'],
            },
            'latest_job': job_data,
        })
