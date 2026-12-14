from django.contrib import admin
from django.contrib.auth.admin import UserAdmin as BaseUserAdmin
from .models import User, StudentProfile, LecturerProfile, AdminProfile, DeviceSession, PasswordResetToken


@admin.register(User)
class UserAdmin(BaseUserAdmin):
    list_display = ('university_id', 'username', 'email', 'role', 'is_active', 'failed_login_attempts', 'lockout_until')
    list_filter = ('role', 'is_active', 'is_staff')
    search_fields = ('university_id', 'username', 'email', 'first_name', 'last_name')
    ordering = ('university_id',)

    fieldsets = (
        (None, {'fields': ('university_id', 'username', 'password')}),
        ('Personal Info', {'fields': ('first_name', 'last_name', 'email', 'phone_number')}),
        ('Role & Permissions', {'fields': ('role', 'is_active', 'is_staff', 'is_superuser', 'groups', 'user_permissions')}),
        ('Security & Lockout', {'fields': ('failed_login_attempts', 'lockout_until', 'must_change_password')}),
        ('Important dates', {'fields': ('last_login', 'date_joined')}),
    )


@admin.register(StudentProfile)
class StudentProfileAdmin(admin.ModelAdmin):
    list_display = ('student_id', 'user', 'department', 'admission_year', 'status')
    search_fields = ('student_id', 'department', 'user__first_name', 'user__last_name')
    list_filter = ('department', 'status', 'admission_year')


@admin.register(LecturerProfile)
class LecturerProfileAdmin(admin.ModelAdmin):
    list_display = ('staff_id', 'user', 'department', 'designation')
    search_fields = ('staff_id', 'department', 'user__first_name', 'user__last_name')
    list_filter = ('department', 'designation')


@admin.register(AdminProfile)
class AdminProfileAdmin(admin.ModelAdmin):
    list_display = ('admin_id', 'user', 'department', 'permission_level')
    search_fields = ('admin_id', 'department')
    list_filter = ('permission_level',)


@admin.register(DeviceSession)
class DeviceSessionAdmin(admin.ModelAdmin):
    list_display = ('user', 'device_name', 'device_id', 'ip_address', 'last_active', 'is_revoked')
    search_fields = ('user__university_id', 'device_name', 'device_id')
    list_filter = ('is_revoked',)


@admin.register(PasswordResetToken)
class PasswordResetTokenAdmin(admin.ModelAdmin):
    list_display = ('user', 'created_at', 'expires_at', 'is_used')
    search_fields = ('user__university_id',)
    list_filter = ('is_used',)
