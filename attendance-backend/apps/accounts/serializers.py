import uuid
import secrets
import string
import hashlib
import re
from datetime import timedelta
from django.contrib.auth import authenticate
from django.contrib.auth.password_validation import validate_password
from django.utils import timezone
from rest_framework import serializers
from rest_framework.exceptions import AuthenticationFailed, ValidationError
from rest_framework_simplejwt.tokens import RefreshToken

from .models import (
    User, StudentProfile, LecturerProfile, DepartmentHeadProfile,
    AdminProfile, DeviceSession, PasswordResetToken
)
from .validators import validate_university_id


def generate_unique_username(first_name='', last_name='', university_id=''):
    parts = [re.sub(r'[^a-z0-9]+', '', part.lower()) for part in (first_name, last_name)]
    parts = [part for part in parts if part]
    if len(parts) == 2:
        base = f"{parts[0]}.{parts[1]}"
    elif parts:
        base = parts[0]
    else:
        base = re.sub(r'[^a-z0-9]+', '.', university_id.lower()).strip('.')
    base = base[:150] or 'dbu.user'
    candidate = base
    counter = 2
    while User.objects.filter(username__iexact=candidate).exists():
        candidate = f"{base}{counter}"
        counter += 1
    return candidate


def generate_temporary_password(length=20):
    if length < 16:
        length = 16
    alphabet = string.ascii_uppercase + string.ascii_lowercase + string.digits + "!@#$%^&*_-+=?"
    while True:
        chars = [
            secrets.choice(string.ascii_uppercase),
            secrets.choice(string.ascii_lowercase),
            secrets.choice(string.digits),
            secrets.choice("!@#$%^&*_-+=?"),
        ]
        chars.extend(secrets.choice(alphabet) for _ in range(length - 4))
        secrets.SystemRandom().shuffle(chars)
        password = ''.join(chars)
        if len(password) >= 16:
            return password


class StudentProfileSerializer(serializers.ModelSerializer):
    class Meta:
        model = StudentProfile
        fields = ['student_id', 'department', 'department_record', 'program',
                  'admission_year', 'status']


class StudentSelfProfileSerializer(serializers.ModelSerializer):
    university_id = serializers.CharField(source='user.university_id', read_only=True)
    full_name = serializers.SerializerMethodField()
    department_name = serializers.CharField(
        source='department_record.name', read_only=True, default=None
    )
    program_name = serializers.CharField(
        source='program.name', read_only=True, default=None
    )
    degree_level = serializers.CharField(
        source='program.degree_level', read_only=True, default=None
    )
    email = serializers.EmailField(source='user.email', read_only=True)
    phone_number = serializers.CharField(source='user.phone_number', read_only=True)
    profile_image = serializers.ImageField(required=False)

    class Meta:
        model = StudentProfile
        fields = [
            'university_id', 'full_name', 'student_id', 'department',
            'department_name', 'department_record', 'program', 'program_name',
            'degree_level', 'admission_year', 'status', 'email', 'phone_number',
            'profile_image'
        ]
        read_only_fields = [
            'university_id', 'full_name', 'student_id', 'department',
            'department_name', 'department_record', 'program', 'program_name',
            'degree_level', 'admission_year', 'status', 'email', 'phone_number'
        ]

    def get_full_name(self, obj):
        name = f"{obj.user.first_name} {obj.user.last_name}".strip()
        return name or obj.user.university_id


class LecturerProfileSerializer(serializers.ModelSerializer):
    class Meta:
        model = LecturerProfile
        fields = ['id', 'staff_id', 'department', 'department_record', 'designation']


class DepartmentHeadProfileSerializer(serializers.ModelSerializer):
    department_name = serializers.CharField(source='department.name', read_only=True)

    class Meta:
        model = DepartmentHeadProfile
        fields = ['head_id', 'department', 'department_name']


class AdminProfileSerializer(serializers.ModelSerializer):
    class Meta:
        model = AdminProfile
        fields = ['admin_id', 'department', 'permission_level']


class UserSerializer(serializers.ModelSerializer):
    student_profile = StudentProfileSerializer(read_only=True)
    lecturer_profile = LecturerProfileSerializer(read_only=True)
    department_head_profile = DepartmentHeadProfileSerializer(read_only=True)
    admin_profile = AdminProfileSerializer(read_only=True)
    department_name = serializers.SerializerMethodField()
    program_name = serializers.SerializerMethodField()

    class Meta:
        model = User
        fields = [
            'id',
            'university_id',
            'username',
            'email',
            'first_name',
            'last_name',
            'role',
            'department_name',
            'program_name',
            'phone_number',
            'must_change_password',
            'is_active',
            'created_at',
            'student_profile',
            'lecturer_profile',
            'department_head_profile',
            'admin_profile',
        ]
        read_only_fields = ['id', 'created_at', 'must_change_password']

    def get_department_name(self, obj):
        student = getattr(obj, 'student_profile', None)
        if student:
            return student.department_record.name if student.department_record else student.department
        lecturer = getattr(obj, 'lecturer_profile', None)
        if lecturer:
            return lecturer.department_record.name if lecturer.department_record else lecturer.department
        department_head = getattr(obj, 'department_head_profile', None)
        if department_head:
            return department_head.department.name
        admin = getattr(obj, 'admin_profile', None)
        return admin.department if admin else None

    def get_program_name(self, obj):
        student = getattr(obj, 'student_profile', None)
        return student.program.name if student and student.program else None


class LoginSerializer(serializers.Serializer):
    university_id = serializers.CharField(required=False, allow_blank=True)
    username = serializers.CharField(required=False, allow_blank=True)
    password = serializers.CharField(required=True, write_only=True)
    device_id = serializers.CharField(required=False, allow_blank=True, default='')
    device_name = serializers.CharField(required=False, allow_blank=True, default='')

    def validate(self, attrs):
        university_id = attrs.get('university_id', '').strip()
        username = attrs.get('username', '').strip()
        login_identifier = username or university_id
        if not login_identifier:
            raise ValidationError({'university_id': 'University ID or username is required.'})
        password = attrs.get('password')
        device_id = attrs.get('device_id', '')
        device_name = attrs.get('device_name', '')

        try:
            user = User.objects.get(username__iexact=login_identifier)
            if not user.username:
                raise User.DoesNotExist
        except User.DoesNotExist:
            try:
                user = User.objects.get(university_id__iexact=login_identifier)
            except User.DoesNotExist:
                raise AuthenticationFailed("Invalid university ID or password.")

        if not user.is_active:
            raise AuthenticationFailed("Account is deactivated. Please contact the administrator.")

        if user.is_locked_out():
            raise AuthenticationFailed(
                "Account is temporarily locked due to repeated failed login attempts. "
                "Please try again later or contact the administrator."
            )

        if not user.check_password(password):
            user.record_failed_login()
            raise AuthenticationFailed("Invalid university ID or password.")

        user.reset_failed_logins()

        # Generate JWT Tokens
        refresh = RefreshToken.for_user(user)
        access_token = str(refresh.access_token)
        refresh_token = str(refresh)

        # Record device session
        jti = refresh.get('jti', '')
        request = self.context.get('request')
        ip_addr = None
        user_agent = ''
        if request:
            ip_addr = request.META.get('REMOTE_ADDR')
            user_agent = request.META.get('HTTP_USER_AGENT', '')

        DeviceSession.objects.create(
            user=user,
            device_id=device_id,
            device_name=device_name or 'Mobile Client',
            refresh_token_jti=jti,
            ip_address=ip_addr,
            user_agent=user_agent,
        )

        return {
            'access': access_token,
            'refresh': refresh_token,
            'user': UserSerializer(user).data,
        }


class ChangePasswordSerializer(serializers.Serializer):
    old_password = serializers.CharField(required=True, write_only=True)
    new_password = serializers.CharField(required=True, write_only=True)
    confirm_password = serializers.CharField(required=True, write_only=True)

    def validate(self, attrs):
        user = self.context['request'].user
        old_password = attrs.get('old_password')
        new_password = attrs.get('new_password')
        confirm_password = attrs.get('confirm_password')

        if not user.check_password(old_password):
            raise ValidationError({'old_password': "Old password is not correct."})

        if new_password != confirm_password:
            raise ValidationError({'confirm_password': "New passwords do not match."})

        if old_password == new_password:
            raise ValidationError({'new_password': "New password must be different from the old password."})

        validate_password(new_password, user=user)
        return attrs

    def save(self):
        user = self.context['request'].user
        user.set_password(self.validated_data['new_password'])
        user.must_change_password = False
        user.password_changed_at = timezone.now()
        user.save(update_fields=['password', 'must_change_password', 'password_changed_at', 'updated_at'])
        DeviceSession.objects.filter(user=user).update(is_revoked=True)
        return user


class FirstLoginPasswordChangeSerializer(ChangePasswordSerializer):
    device_id = serializers.CharField(required=False, allow_blank=True, default='')
    device_name = serializers.CharField(required=False, allow_blank=True, default='')

    def save(self):
        user = self.context['request'].user
        super().save()

        refresh = RefreshToken.for_user(user)
        jti = refresh.get('jti', '')
        request = self.context.get('request')
        DeviceSession.objects.create(
            user=user,
            device_id=self.validated_data.get('device_id', ''),
            device_name=self.validated_data.get('device_name', '') or 'Mobile Client',
            refresh_token_jti=jti,
            ip_address=request.META.get('REMOTE_ADDR') if request else None,
            user_agent=request.META.get('HTTP_USER_AGENT', '') if request else '',
        )
        return {
            'access': str(refresh.access_token),
            'refresh': str(refresh),
            'user': UserSerializer(user).data,
        }


class PasswordResetRequestSerializer(serializers.Serializer):
    university_id = serializers.CharField(required=True)
    email = serializers.EmailField(required=True)

    def validate(self, attrs):
        university_id = attrs.get('university_id', '').strip()
        email = attrs.get('email', '').strip().lower()

        try:
            user = User.objects.get(university_id__iexact=university_id, email__iexact=email)
            attrs['user'] = user
        except User.DoesNotExist:
            attrs['user'] = None
        return attrs

    def create_reset_token(self):
        user = self.validated_data.get('user')
        if not user:
            # Generic response to prevent account enumeration
            return None

        # Expire any previous unexpired tokens
        PasswordResetToken.objects.filter(user=user, is_used=False).update(is_used=True)

        token_str = secrets.token_urlsafe(32)
        reset_obj = PasswordResetToken.objects.create(
            user=user,
            token_hash=hashlib.sha256(token_str.encode('utf-8')).hexdigest(),
            expires_at=timezone.now() + timedelta(hours=1),
        )
        return token_str


class PasswordResetConfirmSerializer(serializers.Serializer):
    token = serializers.CharField(required=True)
    new_password = serializers.CharField(required=True, write_only=True)
    confirm_password = serializers.CharField(required=True, write_only=True)

    def validate(self, attrs):
        token_str = attrs.get('token', '').strip()
        new_password = attrs.get('new_password')
        confirm_password = attrs.get('confirm_password')

        if new_password != confirm_password:
            raise ValidationError({'confirm_password': "Passwords do not match."})

        token_hash = hashlib.sha256(token_str.encode('utf-8')).hexdigest()
        try:
            token_obj = PasswordResetToken.objects.get(token_hash=token_hash)
        except PasswordResetToken.DoesNotExist:
            raise ValidationError({'token': "Invalid or expired recovery token."})

        if not token_obj.is_valid():
            raise ValidationError({'token': "Recovery token has expired or already been used."})

        validate_password(new_password, user=token_obj.user)
        attrs['token_obj'] = token_obj
        return attrs

    def save(self):
        token_obj = self.validated_data['token_obj']
        user = token_obj.user
        user.set_password(self.validated_data['new_password'])
        user.must_change_password = False
        user.password_changed_at = timezone.now()
        user.reset_failed_logins()
        user.save(update_fields=['password', 'must_change_password', 'password_changed_at', 'failed_login_attempts', 'lockout_until', 'updated_at'])
        DeviceSession.objects.filter(user=user).update(is_revoked=True)

        token_obj.is_used = True
        token_obj.save(update_fields=['is_used'])
        return user


class UserProvisionSerializer(serializers.ModelSerializer):
    department = serializers.CharField(required=False, default='General')
    department_id = serializers.IntegerField(required=False, allow_null=True)
    program_id = serializers.IntegerField(required=False, allow_null=True)
    class Meta:
        model = User
        fields = [
            'university_id',
            'email',
            'first_name',
            'last_name',
            'role',
            'phone_number',
            'department',
            'department_id',
            'program_id',
        ]

    def validate(self, attrs):
        role = attrs.get('role', 'STUDENT')
        request = self.context.get('request')
        if role == 'ADMIN':
            if not request or not getattr(request.user, 'is_superuser', False):
                raise ValidationError({'role': 'Only super administrators may create administrator accounts.'})
        if role == 'DEPARTMENT_HEAD':
            department_id = attrs.get('department_id')
            if not department_id:
                raise ValidationError({'department_id': 'Department Head accounts require a department.'})
        if role not in ('STUDENT', 'LECTURER', 'DEPARTMENT_HEAD', 'ADMIN'):
            raise ValidationError({'role': 'Invalid account role.'})
        if attrs.get('program_id') is not None and role != 'STUDENT':
            raise ValidationError({'program_id': 'Only students can be assigned to programs.'})
        return attrs

    def validate_university_id(self, value):
        validate_university_id(value)
        if User.objects.filter(university_id__iexact=value.strip()).exists():
            raise ValidationError("An account with this University ID already exists.")
        return value.strip().upper()

    def create(self, validated_data):
        department = validated_data.pop('department', 'General')
        department_id = validated_data.pop('department_id', None)
        program_id = validated_data.pop('program_id', None)
        raw_password = generate_temporary_password()

        from django.db import transaction
        from apps.academics.models import Department, Program

        department_record = Department.objects.filter(pk=department_id).first() if department_id else None
        program_record = Program.objects.filter(pk=program_id).first() if program_id else None
        if department_id is not None and department_record is None:
            raise ValidationError({'department_id': 'Invalid department.'})
        if program_id is not None and program_record is None:
            raise ValidationError({'program_id': 'Invalid program.'})
        if program_record and department_record is None:
            raise ValidationError({'department_id': 'A department is required for the selected program.'})
        if program_record and department_record and program_record.department_id != department_record.id:
            raise ValidationError({'program_id': 'Program does not belong to the selected department.'})

        with transaction.atomic():
            user = User(
                university_id=validated_data['university_id'],
                username=generate_unique_username(
                    validated_data.get('first_name', ''),
                    validated_data.get('last_name', ''),
                    validated_data['university_id'],
                ),
                email=validated_data.get('email', ''),
                first_name=validated_data.get('first_name', ''),
                last_name=validated_data.get('last_name', ''),
                role=validated_data.get('role', 'STUDENT'),
                phone_number=validated_data.get('phone_number', ''),
                must_change_password=True,
            )
            user.set_password(raw_password)
            user.save()

            if user.role == 'STUDENT':
                StudentProfile.objects.create(
                    user=user,
                    student_id=user.university_id,
                    department=department_record.name if department_record else department,
                    department_record=department_record,
                    program=program_record,
                )
            elif user.role == 'LECTURER':
                LecturerProfile.objects.create(
                    user=user,
                    staff_id=user.university_id,
                    department=department_record.name if department_record else department,
                    department_record=department_record,
                )
            elif user.role == 'DEPARTMENT_HEAD':
                if department_record is None:
                    raise ValidationError({'department_id': 'Department Head accounts require a valid department.'})
                DepartmentHeadProfile.objects.create(
                    user=user,
                    head_id=user.university_id,
                    department=department_record,
                )
            elif user.role == 'ADMIN':
                AdminProfile.objects.create(
                    user=user,
                    admin_id=user.university_id,
                    department=department_record.name if department_record else department,
                )

        user._raw_initial_password = raw_password
        return user
