from rest_framework import serializers
from .models import AttendanceSession, AttendancePhoto
from apps.academics.serializers import CourseSerializer

class AttendanceSessionSerializer(serializers.ModelSerializer):
    course = CourseSerializer(read_only=True)
    course_id = serializers.IntegerField(write_only=True)

    class Meta:
        model = AttendanceSession
        fields = ['id', 'course', 'course_id', 'date', 'is_confirmed']

class AttendancePhotoSerializer(serializers.ModelSerializer):
    class Meta:
        model = AttendancePhoto
        fields = ['id', 'session', 'image', 'uploaded_at']
