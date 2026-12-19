# Student Module

The Phase 5 Student module uses the existing Django REST Framework, JWT authentication,
AndroidX, Retrofit and CameraX architecture.

## Backend capabilities
- Student dashboard and profile
- Enrolled-course filtering
- Daily and weekly schedule access
- Attendance summary and history
- Attendance dispute submission and tracking
- Official academic calendar events and personal planner tasks
- Notifications and read/unread operations
- Face enrollment consent, image upload, submission, status and withdrawal

## Android capabilities
- Real-data student dashboard
- Profile, courses, attendance, schedule, calendar, planner and notification navigation
- CameraX-based face enrollment workflow
- Existing encrypted TokenManager and device biometric unlock remain in use

## Security boundaries
- `IsStudentRole` requires an active authenticated student with a `StudentProfile`.
- Student resources are always resolved through `request.user.student_profile`.
- Course, attendance and personal task queries use enrollment/profile ownership filters.
- Official academic records remain read-only to students.
- Face enrollment cannot be approved by a student.
