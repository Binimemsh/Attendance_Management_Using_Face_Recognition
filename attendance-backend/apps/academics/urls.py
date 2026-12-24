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
from .role_views import (
    DepartmentHeadDashboardView, DepartmentHeadDepartmentView,
    DepartmentHeadProgramView, DepartmentHeadStudentView,
    DepartmentHeadLecturerView, DepartmentHeadCourseView,
    DepartmentHeadScheduleView, DepartmentHeadAttendanceView,
    DepartmentHeadReportView, LecturerDashboardView,
    LecturerCoursesView, LecturerStudentsView, LecturerScheduleView,
    LecturerAssignmentView, LecturerExaminationView, LecturerReportView,
    DepartmentHeadStudentDetailView, DepartmentHeadLecturerDetailView,
    DepartmentHeadProgramDetailView, DepartmentHeadCourseDetailView,
    DepartmentHeadScheduleDetailView, DepartmentHeadAssignmentView,
    DepartmentHeadAssignmentDetailView, DepartmentHeadAttendanceDetailView,
    DepartmentHeadEnrollmentView, DepartmentHeadActivityView, DepartmentHeadAttendanceSessionsView,
    DepartmentHeadOptionsView,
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
    path('department-head/dashboard/', DepartmentHeadDashboardView.as_view()),
    path('department-head/department/', DepartmentHeadDepartmentView.as_view()),
    path('department-head/options/', DepartmentHeadOptionsView.as_view()),
    path('department-head/programs/', DepartmentHeadProgramView.as_view()),
    path('department-head/students/', DepartmentHeadStudentView.as_view()),
    path('department-head/students/<int:pk>/', DepartmentHeadStudentDetailView.as_view()),
    path('department-head/lecturers/', DepartmentHeadLecturerView.as_view()),
    path('department-head/lecturers/<int:pk>/', DepartmentHeadLecturerDetailView.as_view()),
    path('department-head/courses/', DepartmentHeadCourseView.as_view()),
    path('department-head/courses/<int:pk>/', DepartmentHeadCourseDetailView.as_view()),
    path('department-head/programs/<int:pk>/', DepartmentHeadProgramDetailView.as_view()),
    path('department-head/schedules/', DepartmentHeadScheduleView.as_view()),
    path('department-head/schedules/<int:pk>/', DepartmentHeadScheduleDetailView.as_view()),
    path('department-head/assignments/', DepartmentHeadAssignmentView.as_view()),
    path('department-head/assignments/<int:pk>/', DepartmentHeadAssignmentDetailView.as_view()),
    path('department-head/enrollments/', DepartmentHeadEnrollmentView.as_view()),
    path('department-head/attendance/', DepartmentHeadAttendanceView.as_view()),
    path('department-head/attendance/sessions/', DepartmentHeadAttendanceSessionsView.as_view()),
    path('department-head/attendance/sessions/<int:session_id>/', DepartmentHeadAttendanceDetailView.as_view()),
    path('department-head/reports/', DepartmentHeadReportView.as_view()),
    path('department-head/activity/', DepartmentHeadActivityView.as_view()),
    path('lecturer/dashboard/', LecturerDashboardView.as_view()),
    path('lecturer/courses/', LecturerCoursesView.as_view()),
    path('lecturer/students/', LecturerStudentsView.as_view()),
    path('lecturer/schedule/', LecturerScheduleView.as_view()),
    path('lecturer/assignments/', LecturerAssignmentView.as_view()),
    path('lecturer/examinations/', LecturerExaminationView.as_view()),
    path('lecturer/reports/', LecturerReportView.as_view()),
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
