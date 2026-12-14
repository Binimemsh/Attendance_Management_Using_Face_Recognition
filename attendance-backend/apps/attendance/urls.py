from django.urls import path
from .views import CreateAttendanceSessionView, UploadAttendancePhotoView

urlpatterns = [
    path('sessions/create/', CreateAttendanceSessionView.as_view(), name='create-session'),
    path('photos/upload/', UploadAttendancePhotoView.as_view(), name='upload-photo'),
]
