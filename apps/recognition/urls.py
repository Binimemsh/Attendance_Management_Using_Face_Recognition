from django.urls import path
from .views import (
    FaceEnrollmentStartView, FaceEnrollmentImageView, FaceEnrollmentSubmitView,
    FaceEnrollmentStatusView, FaceEnrollmentDeleteView, FaceEnrollmentReviewView,
    ClassroomFaceMatchView, FaceEnrollmentPendingListView
)

urlpatterns = [
    path('enrollment/pending/', FaceEnrollmentPendingListView.as_view(), name='face-enrollment-pending'),
    path('enrollment/start/', FaceEnrollmentStartView.as_view(), name='face-enrollment-start'),
    path('enrollment/images/', FaceEnrollmentImageView.as_view(), name='face-enrollment-images'),
    path('enrollment/submit/', FaceEnrollmentSubmitView.as_view(), name='face-enrollment-submit'),
    path('enrollment/status/', FaceEnrollmentStatusView.as_view(), name='face-enrollment-status'),
    path('enrollment/my-face/', FaceEnrollmentDeleteView.as_view(), name='face-enrollment-delete'),
    path('enrollment/<int:enrollment_id>/review/', FaceEnrollmentReviewView.as_view(), name='face-enrollment-review'),
    path('recognize/', ClassroomFaceMatchView.as_view(), name='classroom-face-recognize'),
]
