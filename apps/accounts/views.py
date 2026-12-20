import secrets
from django.utils import timezone
from rest_framework import status, filters
from rest_framework.views import APIView
from rest_framework.decorators import action
from rest_framework.response import Response
from rest_framework.permissions import AllowAny, IsAuthenticated
from rest_framework_simplejwt.tokens import RefreshToken
from rest_framework_simplejwt.exceptions import TokenError

from .models import (
    User, StudentProfile, LecturerProfile, AdminProfile, DeviceSession,
    PasswordResetToken, StudentNotification
)
from .permissions import IsAdminRole, IsStudentRole
from .serializers import (
    LoginSerializer,
    UserSerializer,
    ChangePasswordSerializer,
    PasswordResetRequestSerializer,
    PasswordResetConfirmSerializer,
    UserProvisionSerializer,
    StudentSelfProfileSerializer,
)
from apps.audit.models import audit_log, AuditLog


class LoginView(APIView):
    permission_classes = [AllowAny]

    def post(self, request):
        serializer = LoginSerializer(data=request.data, context={'request': request})
        serializer.is_valid(raise_exception=True)
        return Response(serializer.validated_data, status=status.HTTP_200_OK)


class LogoutView(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        refresh_token = request.data.get('refresh')
        if not refresh_token:
            return Response(
                {"detail": "Refresh token is required."},
                status=status.HTTP_400_BAD_REQUEST
            )
        try:
            token = RefreshToken(refresh_token)
            jti = token.get('jti', '')
            token.blacklist()

            # Mark corresponding device session as revoked
            DeviceSession.objects.filter(user=request.user, refresh_token_jti=jti).update(is_revoked=True)
        except TokenError as e:
            return Response({"detail": str(e)}, status=status.HTTP_400_BAD_REQUEST)

        return Response({"detail": "Successfully logged out."}, status=status.HTTP_200_OK)


class UserProfileView(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        serializer = UserSerializer(request.user)
        return Response(serializer.data, status=status.HTTP_200_OK)


class StudentProfileView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        profile = request.user.student_profile
        return Response(StudentSelfProfileSerializer(profile).data)

    def patch(self, request):
        profile = request.user.student_profile
        user_fields = {}
        for field in ('email', 'phone_number', 'first_name', 'last_name'):
            if field in request.data:
                user_fields[field] = request.data[field]
        if 'profile_image' in request.FILES:
            profile.profile_image = request.FILES['profile_image']
            profile.save(update_fields=['profile_image'])
        if user_fields:
            for field, value in user_fields.items():
                setattr(request.user, field, value)
            request.user.save(update_fields=list(user_fields.keys()))
        data = dict(request.data)
        protected = {
            'university_id', 'student_id', 'department', 'department_record',
            'program', 'admission_year', 'status'
        }
        if protected.intersection(data):
            return Response(
                {'detail': 'Official academic identity fields are read-only.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        return Response(StudentSelfProfileSerializer(profile).data)


class StudentDashboardView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        from django.utils import timezone
        from apps.academics.models import (
            Enrollment, Semester, ClassSchedule, Assignment, Examination
        )
        from apps.attendance.models import AttendanceRecord

        profile = request.user.student_profile
        current_semester = Semester.objects.filter(is_current=True).first()
        enrollments = Enrollment.objects.filter(
            student=profile, status='ENROLLED'
        ).select_related('course', 'semester')
        if current_semester:
            enrollments = enrollments.filter(semester=current_semester)
        course_ids = list(enrollments.values_list('course_id', flat=True))

        attendance = AttendanceRecord.objects.filter(
            student=profile,
            course_id__in=course_ids
        )
        total = attendance.count()
        present = attendance.filter(status='PRESENT').count()
        late = attendance.filter(status='LATE').count()
        excused = attendance.filter(status='EXCUSED').count()
        absent = attendance.filter(status='ABSENT').count()
        eligible = present + absent + late + excused
        overall_attendance = round(
            ((present + late) / eligible) * 100, 2
        ) if eligible else None

        today = timezone.localdate()
        day_code = today.strftime('%a').upper()[:3]
        today_schedule = []
        if current_semester:
            schedules = ClassSchedule.objects.filter(
                semester=current_semester,
                course_id__in=course_ids,
                day_of_week=day_code
            ).select_related('course', 'lecturer__user', 'classroom').order_by('start_time')
            today_schedule = [{
                'id': item.id,
                'course_id': item.course_id,
                'course_code': item.course.code,
                'course_title': item.course.title,
                'lecturer_name': (
                    f"{item.lecturer.user.first_name} {item.lecturer.user.last_name}".strip()
                    if item.lecturer else None
                ),
                'start_time': item.start_time.isoformat(),
                'end_time': item.end_time.isoformat(),
                'classroom': str(item.classroom) if item.classroom else None,
            } for item in schedules]

        upcoming_assignments = Assignment.objects.filter(
            course_id__in=course_ids,
            deadline__gte=timezone.now()
        ).count() if course_ids else 0
        upcoming_examinations = Examination.objects.filter(
            course_id__in=course_ids,
            date__gte=today
        ).count() if course_ids else 0

        department_name = (
            profile.department_record.name
            if profile.department_record else profile.department
        )
        program_name = profile.program.name if profile.program else None

        return Response({
            'student': {
                'university_id': request.user.university_id,
                'full_name': f"{request.user.first_name} {request.user.last_name}".strip()
                             or request.user.university_id,
                'department': department_name,
                'program': program_name,
                'academic_year': current_semester.academic_year if current_semester else None,
                'semester': current_semester.name if current_semester else None,
            },
            'statistics': {
                'enrolled_courses': len(course_ids),
                'overall_attendance': overall_attendance,
                'classes_attended': present,
                'classes_missed': absent,
                'upcoming_assignments': upcoming_assignments,
                'upcoming_examinations': upcoming_examinations,
                'pending_attendance_disputes': (
                    profile.attendance_disputes.filter(status='PENDING').count()
                ),
                'unread_notifications': (
                    StudentNotification.objects.filter(student=profile, is_read=False).count()
                ),
            },
            'today_schedule': today_schedule,
            'upcoming_activities': [],
            'recent_notifications': [
                {
                    'id': item.id,
                    'title': item.title,
                    'description': item.description,
                    'category': item.category,
                    'is_read': item.is_read,
                    'created_at': item.created_at,
                }
                for item in StudentNotification.objects.filter(
                    student=profile
                ).order_by('-created_at')[:5]
            ],
        })


class ChangePasswordView(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        serializer = ChangePasswordSerializer(data=request.data, context={'request': request})
        serializer.is_valid(raise_exception=True)
        serializer.save()
        return Response({"detail": "Password successfully changed."}, status=status.HTTP_200_OK)


class PasswordResetRequestView(APIView):
    permission_classes = [AllowAny]

    def post(self, request):
        serializer = PasswordResetRequestSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        token_str = serializer.create_reset_token()
        
        # In production, this token would be dispatched via official university SMS/Email.
        # For testing and development, we return token confirmation or token metadata in response.
        return Response({
            "detail": "If the account exists, password recovery instructions have been initiated.",
            "recovery_token": token_str  # Accessible for dev/test verification
        }, status=status.HTTP_200_OK)


class PasswordResetConfirmView(APIView):
    permission_classes = [AllowAny]

    def post(self, request):
        serializer = PasswordResetConfirmSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        serializer.save()
        return Response(
            {"detail": "Password successfully reset. You may now log in with your new credentials."},
            status=status.HTTP_200_OK
        )


class BiometricPolicyView(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        return Response({
            "biometric_allowed": True,
            "allowed_authenticators": ["BIOMETRIC_STRONG"],
            "max_session_days": 7,
            "require_password_after_days": 14,
            "supported_types": ["FINGERPRINT", "FACE"],
            "policy_version": "1.0.0"
        }, status=status.HTTP_200_OK)


class UserProvisionView(APIView):
    permission_classes = [IsAdminRole]

    def post(self, request):
        serializer = UserProvisionSerializer(data=request.data, context={'request': request})
        serializer.is_valid(raise_exception=True)
        user = serializer.save()
        return Response({
            "detail": "Account successfully provisioned.",
            "user": UserSerializer(user).data,
            "temporary_password": getattr(user, '_raw_initial_password', None)
        }, status=status.HTTP_201_CREATED)


class DeviceSessionListView(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        sessions = DeviceSession.objects.filter(user=request.user).order_by('-last_active')[:10]
        data = [{
            "id": str(s.id),
            "device_name": s.device_name,
            "device_id": s.device_id,
            "last_active": s.last_active,
            "created_at": s.created_at,
            "is_revoked": s.is_revoked,
        } for s in sessions]
        return Response(data, status=status.HTTP_200_OK)


# ═══════════════════════════════════════════════════════════════════════════════
#  PHASE 2 — ADMIN USER MANAGEMENT & DASHBOARD
# ═══════════════════════════════════════════════════════════════════════════════

class AdminUserListView(APIView):
    """List, search and filter users. Admin only."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def get(self, request):
        from django.db.models import Q
        qs = User.objects.select_related(
            'student_profile', 'lecturer_profile', 'department_head_profile',
            'department_head_profile__department', 'admin_profile'
        ).order_by('-created_at')

        role = request.query_params.get('role', '').upper()
        if role in ('STUDENT', 'LECTURER', 'DEPARTMENT_HEAD', 'ADMIN'):
            qs = qs.filter(role=role)

        active = request.query_params.get('is_active')
        if active is not None:
            qs = qs.filter(is_active=(active.lower() == 'true'))

        department = request.query_params.get('department', '').strip()
        if department:
            qs = qs.filter(
                Q(student_profile__department_record_id=department) |
                Q(lecturer_profile__department_record_id=department) |
                Q(department_head_profile__department_id=department)
            )

        program = request.query_params.get('program', '').strip()
        if program:
            qs = qs.filter(student_profile__program_id=program)

        search = request.query_params.get('search', '').strip()
        if search:
            qs = qs.filter(
                Q(university_id__icontains=search) |
                Q(first_name__icontains=search) |
                Q(last_name__icontains=search) |
                Q(email__icontains=search)
            )

        try:
            page = int(request.query_params.get('page', 1))
            page_size = int(request.query_params.get('page_size', 20))
        except ValueError:
            page, page_size = 1, 20
        page_size = min(page_size, 100)
        start = (page - 1) * page_size
        total = qs.count()
        qs = list(qs[start: start + page_size])

        return Response({
            'count': total,
            'page': page,
            'page_size': page_size,
            'results': UserSerializer(qs, many=True).data,
        }, status=status.HTTP_200_OK)

    def post(self, request):
        serializer = UserProvisionSerializer(data=request.data, context={'request': request})
        serializer.is_valid(raise_exception=True)
        user = serializer.save()
        audit_log(request.user, 'ACCOUNT_CREATED', target=user,
                  metadata={'role': user.role, 'university_id': user.university_id},
                  request=request)
        return Response({
            'detail': 'Account provisioned.',
            'user': UserSerializer(user).data,
            'temporary_password': getattr(user, '_raw_initial_password', None),
        }, status=status.HTTP_201_CREATED)


class AdminUserDetailView(APIView):
    """Retrieve, update user details. Admin only."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def _get_user(self, pk):
        try:
            return User.objects.select_related(
                'student_profile', 'lecturer_profile',
                'department_head_profile', 'department_head_profile__department',
                'admin_profile').get(pk=pk)
        except User.DoesNotExist:
            return None

    def get(self, request, pk):
        user = self._get_user(pk)
        if not user:
            return Response({'detail': 'User not found.'}, status=status.HTTP_404_NOT_FOUND)
        return Response(UserSerializer(user).data)

    def patch(self, request, pk):
        user = self._get_user(pk)
        if not user:
            return Response({'detail': 'User not found.'}, status=status.HTTP_404_NOT_FOUND)

        ALLOWED = ['first_name', 'last_name', 'email', 'phone_number']
        changed = {}
        for field in ALLOWED:
            if field in request.data:
                setattr(user, field, request.data[field])
                changed[field] = request.data[field]

        if 'department' in request.data:
            dept_val = request.data['department']
            if hasattr(user, 'student_profile'):
                user.student_profile.department = dept_val
                user.student_profile.save(update_fields=['department'])
            elif hasattr(user, 'lecturer_profile'):
                user.lecturer_profile.department = dept_val
                user.lecturer_profile.save(update_fields=['department'])
            changed['department'] = dept_val

        if 'department_id' in request.data:
            from apps.academics.models import Department
            department_id = request.data.get('department_id')
            department = Department.objects.filter(pk=department_id).first()
            if department_id is not None and department is None:
                return Response({'department_id': 'Invalid department.'}, status=status.HTTP_400_BAD_REQUEST)
            if user.role == 'DEPARTMENT_HEAD':
                if department is None:
                    return Response({'department_id': 'Department Head requires a department.'},
                                    status=status.HTTP_400_BAD_REQUEST)
                if hasattr(user, 'department_head_profile'):
                    user.department_head_profile.department = department
                    user.department_head_profile.save(update_fields=['department'])
                else:
                    from apps.accounts.models import DepartmentHeadProfile
                    DepartmentHeadProfile.objects.create(
                        user=user, department=department, head_id=user.university_id
                    )
            profile = getattr(user, 'student_profile', None) or getattr(user, 'lecturer_profile', None)
            if profile:
                profile.department_record = department
                if department:
                    profile.department = department.name
                profile.save()
            changed['department_id'] = department_id

        if 'program_id' in request.data:
            from apps.academics.models import Program
            program_id = request.data.get('program_id')
            program = Program.objects.filter(pk=program_id).first()
            if not hasattr(user, 'student_profile'):
                return Response({'program_id': 'Only students can be assigned to programs.'},
                                status=status.HTTP_400_BAD_REQUEST)
            if program_id is not None and program is None:
                return Response({'program_id': 'Invalid program.'}, status=status.HTTP_400_BAD_REQUEST)
            if program and hasattr(user, 'student_profile'):
                profile_department = user.student_profile.department_record
                if profile_department and program.department_id != profile_department.id:
                    return Response({'program_id': 'Program does not belong to the student department.'},
                                    status=status.HTTP_400_BAD_REQUEST)
            user.student_profile.program = program
            user.student_profile.save(update_fields=['program'])
            changed['program_id'] = program_id

        user.save()
        audit_log(request.user, 'ACCOUNT_UPDATED', target=user,
                  metadata={'changed_fields': list(changed.keys())}, request=request)
        return Response(UserSerializer(user).data)


class AdminUserActivateView(APIView):
    """Activate a deactivated user account."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def post(self, request, pk):
        try:
            user = User.objects.get(pk=pk)
        except User.DoesNotExist:
            return Response({'detail': 'User not found.'}, status=status.HTTP_404_NOT_FOUND)
        if user.is_active:
            return Response({'detail': 'Account is already active.'}, status=status.HTTP_400_BAD_REQUEST)
        user.is_active = True
        user.save(update_fields=['is_active'])
        audit_log(request.user, 'ACCOUNT_ACTIVATED', target=user,
                  metadata={'university_id': user.university_id}, request=request)
        return Response({'detail': 'Account activated.'})


class AdminUserDeactivateView(APIView):
    """Deactivate a user account."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def post(self, request, pk):
        try:
            user = User.objects.get(pk=pk)
        except User.DoesNotExist:
            return Response({'detail': 'User not found.'}, status=status.HTTP_404_NOT_FOUND)
        if user == request.user:
            return Response({'detail': 'You cannot deactivate your own account.'},
                            status=status.HTTP_400_BAD_REQUEST)
        if not user.is_active:
            return Response({'detail': 'Account is already inactive.'}, status=status.HTTP_400_BAD_REQUEST)
        user.is_active = False
        user.save(update_fields=['is_active'])
        DeviceSession.objects.filter(user=user).update(is_revoked=True)
        audit_log(request.user, 'ACCOUNT_DEACTIVATED', target=user,
                  metadata={'university_id': user.university_id}, request=request)
        return Response({'detail': 'Account deactivated.'})


class AdminUserResetPasswordView(APIView):
    """Admin-triggered password reset. Returns temp password; never exposes existing password."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def post(self, request, pk):
        try:
            user = User.objects.get(pk=pk)
        except User.DoesNotExist:
            return Response({'detail': 'User not found.'}, status=status.HTTP_404_NOT_FOUND)

        raw_password = f"DBUtemp@{secrets.token_hex(4)}!"
        user.set_password(raw_password)
        user.must_change_password = True
        user.failed_login_attempts = 0
        user.lockout_until = None
        user.save()
        DeviceSession.objects.filter(user=user).update(is_revoked=True)
        PasswordResetToken.objects.filter(user=user, is_used=False).update(is_used=True)

        audit_log(request.user, 'PASSWORD_RESET_BY_ADMIN', target=user,
                  metadata={'university_id': user.university_id}, request=request)
        return Response({
            'detail': 'Password reset. User must change on next login.',
            'temporary_password': raw_password,
        })


class AdminDashboardStatsView(APIView):
    """Real-time dashboard statistics for the admin panel."""
    permission_classes = [IsAuthenticated, IsAdminRole]

    def get(self, request):
        from datetime import timedelta
        from apps.academics.models import Department, Program, Course, Classroom
        from apps.audit.models import AuditLog
        from apps.audit.serializers import AuditLogSerializer

        seven_days_ago = timezone.now() - timedelta(days=7)

        return Response({
            'total_students': User.objects.filter(role='STUDENT').count(),
            'total_lecturers': User.objects.filter(role='LECTURER').count(),
            'total_admins': User.objects.filter(role='ADMIN').count(),
            'active_accounts': User.objects.filter(is_active=True).count(),
            'inactive_accounts': User.objects.filter(is_active=False).count(),
            'recent_accounts_7d': User.objects.filter(created_at__gte=seven_days_ago).count(),
            'total_departments': Department.objects.count(),
            'total_programs': Program.objects.count(),
            'total_courses': Course.objects.count(),
            'total_classrooms': Classroom.objects.count(),
            'recent_audit_logs': AuditLogSerializer(
                AuditLog.objects.select_related('actor').order_by('-timestamp')[:10],
                many=True
            ).data,
        })


class StudentNotificationListView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        notifications = StudentNotification.objects.filter(
            student=request.user.student_profile
        ).order_by('-created_at')
        unread = request.query_params.get('unread')
        if unread is not None:
            notifications = notifications.filter(is_read=(unread.lower() == 'false'))
        return Response([{
            'id': item.id,
            'title': item.title,
            'description': item.description,
            'category': item.category,
            'is_read': item.is_read,
            'navigation_destination': item.navigation_destination,
            'related_entity_type': item.related_entity_type,
            'related_entity_id': item.related_entity_id,
            'created_at': item.created_at,
        } for item in notifications])


class StudentNotificationDetailView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request, pk):
        item = StudentNotification.objects.filter(
            pk=pk, student=request.user.student_profile
        ).first()
        if not item:
            return Response({'detail': 'Notification not found.'}, status=status.HTTP_404_NOT_FOUND)
        return Response({
            'id': item.id,
            'title': item.title,
            'description': item.description,
            'category': item.category,
            'is_read': item.is_read,
            'navigation_destination': item.navigation_destination,
            'related_entity_type': item.related_entity_type,
            'related_entity_id': item.related_entity_id,
            'created_at': item.created_at,
        })


class StudentNotificationReadView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def post(self, request, pk):
        item = StudentNotification.objects.filter(
            pk=pk, student=request.user.student_profile
        ).first()
        if not item:
            return Response({'detail': 'Notification not found.'}, status=status.HTTP_404_NOT_FOUND)
        item.is_read = True
        item.save(update_fields=['is_read'])
        return Response({'detail': 'Notification marked as read.'})


class StudentNotificationReadAllView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def post(self, request):
        updated = StudentNotification.objects.filter(
            student=request.user.student_profile, is_read=False
        ).update(is_read=True)
        return Response({'detail': 'All notifications marked as read.', 'updated': updated})
