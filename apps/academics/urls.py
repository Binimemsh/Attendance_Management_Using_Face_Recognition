from rest_framework.routers import DefaultRouter
from django.urls import path, include
from .views import (
    DepartmentViewSet, ProgramViewSet, SemesterViewSet, CourseViewSet,
    ClassroomViewSet, ClassScheduleViewSet, EnrollmentViewSet, LecturerAssignmentViewSet
    , StudentCourseListView, StudentCourseDetailView, StudentCourseScheduleView,
    StudentScheduleView, StudentScheduleTodayView, StudentScheduleWeekView,
    StudentPlannerView, StudentPlannerDetailView, StudentCalendarView,
    StudentAssignmentListView, StudentExaminationListView,
    AcademicCalendarEventViewSet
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
router.register(r'calendar-events', AcademicCalendarEventViewSet, basename='calendar-event')

urlpatterns = [
    path('student/courses/', StudentCourseListView.as_view(), name='student-courses'),
    path('student/courses/<int:course_id>/', StudentCourseDetailView.as_view(), name='student-course-detail'),
    path('student/courses/<int:course_id>/schedule/', StudentCourseScheduleView.as_view(), name='student-course-schedule'),
    path('student/schedule/', StudentScheduleView.as_view(), name='student-schedule'),
    path('student/schedule/today/', StudentScheduleTodayView.as_view(), name='student-schedule-today'),
    path('student/schedule/week/', StudentScheduleWeekView.as_view(), name='student-schedule-week'),
    path('student/planner/', StudentPlannerView.as_view(), name='student-planner'),
    path('student/planner/<int:task_id>/', StudentPlannerDetailView.as_view(), name='student-planner-detail'),
    path('student/calendar/', StudentCalendarView.as_view(), name='student-calendar'),
    path('student/assignments/', StudentAssignmentListView.as_view(), name='student-assignments'),
    path('student/examinations/', StudentExaminationListView.as_view(), name='student-examinations'),
    path('', include(router.urls)),
]
