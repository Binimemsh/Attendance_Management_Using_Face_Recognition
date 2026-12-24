from django.urls import path
from .views import (
    CreateAttendanceSessionView, UploadAttendancePhotoView,
    StudentAttendanceSummaryView, StudentAttendanceListView,
    StudentAttendanceDetailView, StudentAttendanceDisputeView,
    StudentCourseAttendanceSummaryView, StudentCourseAttendanceHistoryView,
    StudentAttendanceDisputeListView, StudentAttendanceDisputeDetailView
    , LecturerAttendanceSessionView, LecturerManualAttendanceView,
    LecturerConfirmAttendanceView, LecturerAttendanceSessionDetailView
)

urlpatterns = [
    path('lecturer/attendance/sessions/', LecturerAttendanceSessionView.as_view(), name='lecturer-attendance-sessions'),
    path('lecturer/attendance/sessions/<int:session_id>/', LecturerAttendanceSessionDetailView.as_view(), name='lecturer-attendance-session-detail'),
    path('lecturer/attendance/manual/', LecturerManualAttendanceView.as_view(), name='lecturer-manual-attendance'),
    path('lecturer/attendance/sessions/<int:session_id>/confirm/', LecturerConfirmAttendanceView.as_view(), name='lecturer-confirm-attendance'),
    path('student/attendance/disputes/', StudentAttendanceDisputeListView.as_view(), name='student-attendance-dispute-list'),
    path('student/attendance/disputes/<int:dispute_id>/', StudentAttendanceDisputeDetailView.as_view(), name='student-attendance-dispute-detail'),
    path('student/courses/<int:course_id>/attendance-summary/', StudentCourseAttendanceSummaryView.as_view(), name='student-course-attendance-summary'),
    path('student/courses/<int:course_id>/attendance-history/', StudentCourseAttendanceHistoryView.as_view(), name='student-course-attendance-history'),
    path('student/attendance/summary/', StudentAttendanceSummaryView.as_view(), name='student-attendance-summary'),
    path('student/attendance/', StudentAttendanceListView.as_view(), name='student-attendance-list'),
    path('student/attendance/<int:attendance_id>/', StudentAttendanceDetailView.as_view(), name='student-attendance-detail'),
    path('student/attendance/<int:attendance_id>/disputes/', StudentAttendanceDisputeView.as_view(), name='student-attendance-dispute'),
    path('sessions/create/', CreateAttendanceSessionView.as_view(), name='create-session'),
    path('photos/upload/', UploadAttendancePhotoView.as_view(), name='upload-photo'),
]
