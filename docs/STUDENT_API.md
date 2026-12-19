# Student API Reference

All endpoints require a JWT bearer token and an active STUDENT account.

## Core
- `GET /api/v1/student/dashboard/`
- `GET /api/v1/student/profile/`
- `PATCH /api/v1/student/profile/`

## Courses and timetable
- `GET /api/v1/student/courses/`
- `GET /api/v1/student/courses/{course_id}/`
- `GET /api/v1/student/courses/{course_id}/schedule/`
- `GET /api/v1/student/schedule/`
- `GET /api/v1/student/schedule/today/`
- `GET /api/v1/student/schedule/week/`

## Attendance
- `GET /api/v1/student/attendance/summary/`
- `GET /api/v1/student/attendance/`
- `GET /api/v1/student/attendance/{attendance_id}/`
- `POST /api/v1/student/attendance/{attendance_id}/disputes/`
- `GET /api/v1/student/attendance/disputes/`
- `GET /api/v1/student/attendance/disputes/{dispute_id}/`

## Planner and calendar
- `GET|POST /api/v1/student/planner/`
- `GET|PATCH|DELETE /api/v1/student/planner/{task_id}/`
- `GET /api/v1/student/calendar/`

## Notifications
- `GET /api/v1/student/notifications/`
- `POST /api/v1/student/notifications/{notification_id}/read/`
- `POST /api/v1/student/notifications/read-all/`

## Face enrollment
- `POST /api/v1/recognition/enrollment/start/` with `{"consent": true}`
- `POST /api/v1/recognition/enrollment/images/` multipart image and sequence
- `POST /api/v1/recognition/enrollment/submit/`
- `GET /api/v1/recognition/enrollment/status/`
- `DELETE /api/v1/recognition/enrollment/my-face/`
- `POST /api/v1/recognition/enrollment/{id}/review/` for authorized Admin or Lecturer staff
