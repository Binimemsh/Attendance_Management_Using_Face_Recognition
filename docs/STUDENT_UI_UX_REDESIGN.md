# Complete Student UI/UX Redesign

## Screen inventory
- Student Dashboard
- Student Profile
- Settings
- My Courses
- My Attendance
- Timetable
- Academic Calendar
- Study Planner
- Notifications
- Face Enrollment
- Face Enrollment Status and Verification

## Design system
The Student module uses existing enterprise tokens:
- Deep navy primary
- Professional blue secondary
- White/light-neutral surfaces
- Charcoal and muted-gray typography
- Restrained status and border colors
- Shared elevated card, section title, app bar and button styles

## Redesign implementation
- Student Dashboard has a top app bar, profile initials, notification unread badge,
  academic overview, today's classes, upcoming activities, quick navigation and bottom navigation.
- Secondary destinations use one coherent screen shell with toolbar, loading,
  retry/error and empty states.
- Profile separates personal and university-controlled academic information.
- Settings preserves existing password, biometric, privacy and logout flows.
- Planner supports create/edit through native dialogs and reloads real backend data.
- Notifications support read-one and read-all operations.
- Face Enrollment retains the real CameraX preview and automatic FRONT, LEFT,
  RIGHT sequence, plus review and individual retake controls.

## Interaction states
Screens display loading, unauthorized, network/server errors, retry, empty data
and successful real-data rendering. Logout confirmation remains native and destructive actions require confirmation.
