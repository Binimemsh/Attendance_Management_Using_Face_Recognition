from rest_framework import serializers
from .models import (
    Department, Program, Semester, Course, Classroom,
    ClassSchedule, Enrollment, LecturerAssignment,
    AcademicCalendarEvent
)
from apps.accounts.models import LecturerProfile, StudentProfile
from apps.accounts.serializers import LecturerProfileSerializer, StudentProfileSerializer


class AcademicCalendarEventSerializer(serializers.ModelSerializer):
    class Meta:
        model = AcademicCalendarEvent
        fields = [
            'id', 'title', 'description', 'category', 'start_date', 'end_date',
            'is_all_day', 'start_time', 'end_time', 'status', 'created_at', 'updated_at'
        ]
        read_only_fields = ['id', 'created_at', 'updated_at']


# ─────────────── Department ───────────────

class DepartmentSerializer(serializers.ModelSerializer):
    class Meta:
        model = Department
        fields = ['id', 'name', 'code', 'description', 'status', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']


# ─────────────── Program ────────────────

class ProgramSerializer(serializers.ModelSerializer):
    department_name = serializers.CharField(source='department.name', read_only=True)

    class Meta:
        model = Program
        fields = ['id', 'name', 'code', 'department', 'department_name',
                  'degree_level', 'duration_years', 'status', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']


# ─────────────── Semester ───────────────

class SemesterSerializer(serializers.ModelSerializer):
    class Meta:
        model = Semester
        fields = ['id', 'name', 'academic_year', 'start_date', 'end_date',
                  'status', 'is_current', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']

    def validate(self, attrs):
        start = attrs.get('start_date')
        end = attrs.get('end_date')
        if start and end and end <= start:
            raise serializers.ValidationError({'end_date': 'End date must be after start date.'})
        return attrs


# ─────────────── Course ─────────────────

class CourseSerializer(serializers.ModelSerializer):
    department_name = serializers.CharField(source='department.name', read_only=True)
    program_name = serializers.CharField(source='program.name', read_only=True)

    class Meta:
        model = Course
        fields = ['id', 'code', 'title', 'credit_hours', 'department', 'department_name',
                  'program', 'program_name', 'description', 'status', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']

    def validate(self, attrs):
        department = attrs.get('department')
        program = attrs.get('program')
        if self.instance:
            department = department or self.instance.department
            program = program if 'program' in attrs else self.instance.program
        if department and program and program.department_id != department.id:
            raise serializers.ValidationError(
                {'program': 'Program must belong to the selected department.'}
            )
        return attrs


# ─────────────── Classroom ──────────────

class ClassroomSerializer(serializers.ModelSerializer):
    class Meta:
        model = Classroom
        fields = ['id', 'name', 'building', 'capacity', 'room_type',
                  'is_available', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']


# ─────────────── ClassSchedule ──────────

class ClassScheduleSerializer(serializers.ModelSerializer):
    course_title = serializers.CharField(source='course.title', read_only=True)
    course_code = serializers.CharField(source='course.code', read_only=True)
    lecturer_name = serializers.SerializerMethodField()
    classroom_label = serializers.SerializerMethodField()
    semester_label = serializers.CharField(source='semester.__str__', read_only=True)

    class Meta:
        model = ClassSchedule
        fields = ['id', 'course', 'course_code', 'course_title',
                  'lecturer', 'lecturer_name',
                  'classroom', 'classroom_label',
                  'semester', 'semester_label',
                  'academic_year', 'day_of_week', 'start_time', 'end_time',
                  'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']

    def get_lecturer_name(self, obj):
        if obj.lecturer:
            u = obj.lecturer.user
            return f"{u.first_name} {u.last_name}".strip() or u.university_id
        return None

    def get_classroom_label(self, obj):
        if obj.classroom:
            return str(obj.classroom)
        return None

    def validate(self, attrs):
        start = attrs.get('start_time')
        end = attrs.get('end_time')
        if start and end and end <= start:
            raise serializers.ValidationError({'end_time': 'End time must be after start time.'})
        return attrs

    def create(self, validated_data):
        instance = ClassSchedule(**validated_data)
        instance.clean()   # run conflict validation
        instance.save()
        return instance

    def update(self, instance, validated_data):
        for attr, value in validated_data.items():
            setattr(instance, attr, value)
        instance.clean()
        instance.save()
        return instance


# ─────────────── Enrollment ─────────────

class EnrollmentSerializer(serializers.ModelSerializer):
    student_id = serializers.CharField(source='student.student_id', read_only=True)
    student_name = serializers.SerializerMethodField()
    course_code = serializers.CharField(source='course.code', read_only=True)
    course_title = serializers.CharField(source='course.title', read_only=True)
    semester_label = serializers.CharField(source='semester.__str__', read_only=True)

    class Meta:
        model = Enrollment
        fields = ['id', 'student', 'student_id', 'student_name',
                  'course', 'course_code', 'course_title',
                  'semester', 'semester_label',
                  'academic_year', 'status', 'date_enrolled']
        read_only_fields = ['id', 'date_enrolled']

    def get_student_name(self, obj):
        u = obj.student.user
        return f"{u.first_name} {u.last_name}".strip() or u.university_id

    def validate(self, attrs):
        student = attrs.get('student')
        course = attrs.get('course')
        semester = attrs.get('semester')
        # For updates, use existing instance values as fallback
        if self.instance:
            student = student or self.instance.student
            course = course or self.instance.course
            semester = semester or self.instance.semester

        qs = Enrollment.objects.filter(student=student, course=course, semester=semester)
        if self.instance:
            qs = qs.exclude(pk=self.instance.pk)
        if qs.exists():
            raise serializers.ValidationError(
                "Student is already enrolled in this course for the selected semester.")
        return attrs


# ─────────────── LecturerAssignment ─────

class LecturerAssignmentSerializer(serializers.ModelSerializer):
    lecturer_staff_id = serializers.CharField(source='lecturer.staff_id', read_only=True)
    lecturer_name = serializers.SerializerMethodField()
    course_code = serializers.CharField(source='course.code', read_only=True)
    course_title = serializers.CharField(source='course.title', read_only=True)
    semester_label = serializers.CharField(source='semester.__str__', read_only=True)

    class Meta:
        model = LecturerAssignment
        fields = ['id', 'lecturer', 'lecturer_staff_id', 'lecturer_name',
                  'course', 'course_code', 'course_title',
                  'semester', 'semester_label',
                  'academic_year', 'status', 'created_at', 'updated_at']
        read_only_fields = ['id', 'created_at', 'updated_at']

    def get_lecturer_name(self, obj):
        u = obj.lecturer.user
        return f"{u.first_name} {u.last_name}".strip() or u.university_id

    def validate(self, attrs):
        lecturer = attrs.get('lecturer')
        course = attrs.get('course')
        semester = attrs.get('semester')
        if self.instance:
            lecturer = lecturer or self.instance.lecturer
            course = course or self.instance.course
            semester = semester or self.instance.semester

        qs = LecturerAssignment.objects.filter(lecturer=lecturer, course=course, semester=semester)
        if self.instance:
            qs = qs.exclude(pk=self.instance.pk)
        if qs.exists():
            raise serializers.ValidationError(
                "Lecturer is already assigned to this course for the selected semester.")
        return attrs
