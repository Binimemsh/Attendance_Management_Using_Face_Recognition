from rest_framework.routers import DefaultRouter
from django.urls import path, include
from .views import (
    DepartmentViewSet, ProgramViewSet, SemesterViewSet, CourseViewSet,
    ClassroomViewSet, ClassScheduleViewSet, EnrollmentViewSet, LecturerAssignmentViewSet
)

router = DefaultRouter()
router.register(r'departments', DepartmentViewSet, basename='department')
router.register(r'programs', ProgramViewSet, basename='program')
router.register(r'semesters', SemesterViewSet, basename='semester')
router.register(r'courses', CourseViewSet, basename='course')
router.register(r'classrooms', ClassroomViewSet, basename='classroom')
router.register(r'schedules', ClassScheduleViewSet, basename='schedule')
router.register(r'enrollments', EnrollmentViewSet, basename='enrollment')
router.register(r'assignments', LecturerAssignmentViewSet, basename='assignment')

urlpatterns = [
    path('', include(router.urls)),
]
