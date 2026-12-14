from rest_framework import generics, status
from rest_framework.response import Response
from rest_framework.permissions import IsAuthenticated
from .models import AttendanceSession, AttendancePhoto
from .serializers import AttendanceSessionSerializer, AttendancePhotoSerializer
from apps.academics.models import Course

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
