from django.contrib import admin
from .models import (
    Department, Program, Semester, Course, Classroom,
    ClassSchedule, Enrollment, LecturerAssignment
)


@admin.register(Department)
class DepartmentAdmin(admin.ModelAdmin):
    list_display = ['code', 'name', 'status', 'created_at']
    search_fields = ['code', 'name']
    list_filter = ['status']


@admin.register(Program)
class ProgramAdmin(admin.ModelAdmin):
    list_display = ['code', 'name', 'department', 'degree_level', 'status']
    search_fields = ['code', 'name']
    list_filter = ['degree_level', 'status', 'department']


@admin.register(Semester)
class SemesterAdmin(admin.ModelAdmin):
    list_display = ['name', 'academic_year', 'status', 'is_current', 'start_date', 'end_date']
    list_filter = ['status', 'is_current']


@admin.register(Course)
class CourseAdmin(admin.ModelAdmin):
    list_display = ['code', 'title', 'credit_hours', 'department', 'status']
    search_fields = ['code', 'title']
    list_filter = ['status', 'department']


@admin.register(Classroom)
class ClassroomAdmin(admin.ModelAdmin):
    list_display = ['name', 'building', 'capacity', 'room_type', 'is_available']
    list_filter = ['room_type', 'is_available', 'building']


@admin.register(ClassSchedule)
class ClassScheduleAdmin(admin.ModelAdmin):
    list_display = ['course', 'lecturer', 'classroom', 'day_of_week', 'start_time', 'end_time', 'semester']
    list_filter = ['day_of_week', 'semester']
    search_fields = ['course__code', 'lecturer__staff_id']


@admin.register(Enrollment)
class EnrollmentAdmin(admin.ModelAdmin):
    list_display = ['student', 'course', 'semester', 'status', 'date_enrolled']
    list_filter = ['status', 'semester']
    search_fields = ['student__student_id', 'course__code']


@admin.register(LecturerAssignment)
class LecturerAssignmentAdmin(admin.ModelAdmin):
    list_display = ['lecturer', 'course', 'semester', 'status']
    list_filter = ['status', 'semester']
    search_fields = ['lecturer__staff_id', 'course__code']
