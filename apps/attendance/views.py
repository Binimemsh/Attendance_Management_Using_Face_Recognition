from rest_framework import generics, status
from rest_framework.response import Response
from rest_framework.permissions import IsAuthenticated
from .models import AttendanceSession, AttendancePhoto
from .serializers import AttendanceSessionSerializer, AttendancePhotoSerializer
from apps.academics.models import Course
from apps.accounts.permissions import IsStudentRole
from rest_framework.exceptions import NotFound
from django.utils import timezone
from apps.academics.models import Enrollment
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
