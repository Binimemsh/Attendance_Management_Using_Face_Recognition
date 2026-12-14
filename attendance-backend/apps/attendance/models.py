from django.db import models
from apps.academics.models import Course

class AttendanceSession(models.Model):
    course = models.ForeignKey(Course, on_delete=models.CASCADE)
    date = models.DateTimeField(auto_now_add=True)
    is_confirmed = models.BooleanField(default=False)

    def __str__(self):
        return f"Session: {self.course.code} on {self.date.strftime('%Y-%m-%d')}"

class AttendancePhoto(models.Model):
    session = models.ForeignKey(AttendanceSession, on_delete=models.CASCADE, related_name='photos')
    image = models.ImageField(upload_to='attendance_photos/')
    uploaded_at = models.DateTimeField(auto_now_add=True)

    def __str__(self):
        return f"Photo for Session {self.session.id}"
