import datetime

import pytest
from django.core.files.uploadedfile import SimpleUploadedFile
from rest_framework.test import APIClient

from apps.accounts.models import User, DepartmentHeadProfile, LecturerProfile, StudentProfile
from apps.academics.models import (
    Department, Program, Semester, Course, Classroom, ClassSchedule,
    Enrollment, LecturerAssignment,
)
from apps.attendance.models import AttendanceSession, AttendanceRecord


@pytest.fixture
def departments(db):
    cs = Department.objects.create(name='Computer Science', code='CS')
    math = Department.objects.create(name='Mathematics', code='MATH')
    return cs, math


@pytest.fixture
def role_users(db, departments):
    cs, math = departments
    head_user = User.objects.create_user(
        university_id='DBUHEADROLE1',
        username='head.cs',
        password='HeadPass1234!',
        role='DEPARTMENT_HEAD',
    )
    DepartmentHeadProfile.objects.create(
        user=head_user, head_id=head_user.university_id, department=cs
    )
    lecturer_user = User.objects.create_user(
        university_id='DBULECROLE1',
        username='lecturer.cs',
        password='LecturerPass1234!',
        role='LECTURER',
    )
    lecturer = LecturerProfile.objects.create(
        user=lecturer_user,
        staff_id=lecturer_user.university_id,
        department='Computer Science',
        department_record=cs,
    )
    other_head = User.objects.create_user(
        university_id='DBUHEADROLE2',
        username='head.math',
        password='HeadPass1234!',
        role='DEPARTMENT_HEAD',
    )
    DepartmentHeadProfile.objects.create(
        user=other_head, head_id=other_head.university_id, department=math
    )
    student_user = User.objects.create_user(
        university_id='DBUSTUDROLE1',
        username='student.cs',
        password='StudentPass1234!',
        role='STUDENT',
    )
    student = StudentProfile.objects.create(
        user=student_user,
        student_id=student_user.university_id,
        department='Computer Science',
        department_record=cs,
    )
    return head_user, lecturer_user, lecturer, student_user, student, other_head


@pytest.fixture
def academic_data(db, departments, role_users):
    cs, math = departments
    _, _, lecturer, _, student, _ = role_users
    program = Program.objects.create(
        name='BSc Computer Science',
        code='BSCS',
        department=cs,
    )
    semester = Semester.objects.create(
        name='Semester 1',
        academic_year='2026/2027',
        start_date=datetime.date(2026, 9, 1),
        end_date=datetime.date(2027, 1, 31),
        status='ACTIVE',
    )
    course = Course.objects.create(
        code='CS101',
        title='Introduction to Computing',
        department=cs,
        program=program,
    )
    other_course = Course.objects.create(
        code='MATH101',
        title='Calculus',
        department=math,
    )
    LecturerAssignment.objects.create(
        lecturer=lecturer,
        course=course,
        semester=semester,
        academic_year='2026/2027',
    )
    Enrollment.objects.create(
        student=student,
        course=course,
        semester=semester,
        academic_year='2026/2027',
    )
    return cs, math, program, semester, course, other_course


def test_department_head_dashboard_is_department_scoped(role_users, academic_data):
    head, _, _, _, _, _ = role_users
    client = APIClient()
    client.force_authenticate(head)
    response = client.get('/api/v1/department-head/dashboard/')
    assert response.status_code == 200
    assert response.data['department']['code'] == 'CS'
    assert response.data['statistics']['total_students'] == 1


def test_department_head_attendance_sessions_are_filtered_and_read_only(role_users, academic_data):
    head, _, lecturer, _, student, other_head = role_users
    _, _, program, semester, course, _ = academic_data
    session = AttendanceSession.objects.create(
        course=course, lecturer=lecturer, semester=semester
    )
    AttendanceRecord.objects.create(
        student=student, session=session, course=course, status='LATE'
    )
    client = APIClient()
    client.force_authenticate(head)
    today = datetime.date.today().isoformat()
    response = client.get(
        '/api/v1/department-head/attendance/sessions/',
        {
            'page': 1, 'page_size': 10, 'program': program.id,
            'lecturer': lecturer.id, 'status': 'late',
            'start': today, 'end': today,
        },
    )
    assert response.status_code == 200
    assert response.data['count'] == 1
    item = response.data['results'][0]
    assert item['session_id'] == session.id
    assert item['summary']['LATE'] == 1
    assert item['attendance_percentage'] == 100
    assert client.post(
        f'/api/v1/department-head/attendance/sessions/{session.id}/'
    ).status_code == 405

    client.force_authenticate(other_head)
    assert client.get(
        f'/api/v1/department-head/attendance/sessions/{session.id}/'
    ).status_code == 404


def test_department_head_reports_include_summaries_and_descriptive_csv(role_users, academic_data):
    head, _, lecturer, _, student, _ = role_users
    _, _, program, semester, course, _ = academic_data
    student.program = program
    student.save(update_fields=['program'])
    session = AttendanceSession.objects.create(
        course=course, lecturer=lecturer, semester=semester
    )
    AttendanceRecord.objects.create(
        student=student, session=session, course=course, status='PRESENT'
    )
    client = APIClient()
    client.force_authenticate(head)
    report = client.get('/api/v1/department-head/reports/')
    assert report.status_code == 200
    assert report.data['enrollment_by_program'][0]['enrollment_count'] == 1
    assert report.data['lecturer_workload'][0]['assigned_courses'] == 1
    assert report.data['attendance_summary']['counts']['PRESENT'] == 1
    assert report.data['student_attendance'][0]['attendance_percentage'] == 100
    csv_report = client.get('/api/v1/department-head/reports/?format=csv&program=%s' % program.id)
    assert csv_report.status_code == 200, csv_report.content
    assert 'Department attendance report' in csv_report.content.decode()
    assert 'Student ID,Student name,Course code' in csv_report.content.decode()


def test_department_head_options_are_authenticated_and_department_scoped(role_users, academic_data):
    head, *_ = role_users
    _, _, _, _, own_course, other_course = academic_data
    client = APIClient()
    assert client.get('/api/v1/department-head/options/').status_code == 401
    client.force_authenticate(head)
    response = client.get('/api/v1/department-head/options/')
    assert response.status_code == 200
    ids = {item['id'] for item in response.data['courses']}
    assert own_course.id in ids
    assert other_course.id not in ids


def test_department_head_schedule_validates_assignment_and_time(role_users, academic_data):
    head, _, lecturer, _, _, _ = role_users
    _, _, _, semester, course, _ = academic_data
    classroom = Classroom.objects.create(name='B-101', building='Main')
    client = APIClient()
    client.force_authenticate(head)
    payload = {
        'course': course.id,
        'lecturer': lecturer.id,
        'classroom': classroom.id,
        'semester': semester.id,
        'academic_year': semester.academic_year,
        'day_of_week': 'MON',
        'start_time': '10:00',
        'end_time': '09:00',
    }
    invalid_time = client.post('/api/v1/department-head/schedules/', payload)
    assert invalid_time.status_code == 400
    assert 'End time must be after start time' in str(invalid_time.data)

    unassigned_course = Course.objects.create(
        code='CS202', title='Unassigned course', department=course.department
    )
    payload['course'] = unassigned_course.id
    payload['end_time'] = '11:00'
    unassigned = client.post('/api/v1/department-head/schedules/', payload)
    assert unassigned.status_code == 400
    assert 'not assigned to this course' in str(unassigned.data)

    invalid_course = {**payload, 'course': 'CSJ - java'}
    invalid_reference = client.post('/api/v1/department-head/schedules/', invalid_course)
    assert invalid_reference.status_code == 400

    payload['course'] = course.id
    created = client.post('/api/v1/department-head/schedules/', payload)
    assert created.status_code == 201
    schedule = ClassSchedule.objects.get(pk=created.data['id'])
    assert schedule.start_time == datetime.time(10, 0)
    assert schedule.end_time == datetime.time(11, 0)


def test_department_head_cannot_see_math_students(role_users, academic_data):
    head, _, _, _, _, other_head = role_users
    cs, math, *_ = academic_data
    other_student = StudentProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBUSTUDROLE2',
            username='student.math',
            password='StudentPass1234!',
            role='STUDENT',
        ),
        student_id='DBUSTUDROLE2',
        department='Mathematics',
        department_record=math,
    )
    client = APIClient()
    client.force_authenticate(head)
    data = client.get('/api/v1/department-head/students/').data
    ids = [item['student_id'] for item in data]
    assert 'DBUSTUDROLE1' in ids
    assert other_student.student_id not in ids


def test_department_head_cannot_create_cross_department_course(role_users, academic_data):
    head, _, _, _, _, _ = role_users
    cs, math, *_ = academic_data
    client = APIClient()
    client.force_authenticate(head)
    response = client.post('/api/v1/department-head/courses/', {
        'code': 'CS999',
        'title': 'Valid own department course',
        'credit_hours': 3,
        'program': 999999,
    })
    assert response.status_code == 400


def test_department_head_course_rejects_non_numeric_program_id(role_users, academic_data):
    head, *_ = role_users
    _, _, _, _, course, _ = academic_data
    client = APIClient()
    client.force_authenticate(head)
    invalid_program = {
        'code': 'CS999',
        'title': 'Valid course',
        'credit_hours': 3,
        'program': 'unde2134',
    }
    response = client.post('/api/v1/department-head/courses/', invalid_program)
    assert response.status_code == 400
    assert response.data['program'] == 'Choose a valid program from this department.'

    response = client.patch(
        f'/api/v1/department-head/courses/{course.id}/',
        {'program': 'unde2134'},
    )
    assert response.status_code == 400
    assert response.data['program'] == 'Choose a valid program from this department.'


def test_lecturer_dashboard_and_course_scope(role_users, academic_data):
    _, lecturer_user, _, _, _, _ = role_users
    cs, math, program, semester, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(lecturer_user)
    dashboard = client.get('/api/v1/lecturer/dashboard/')
    assert dashboard.status_code == 200
    assert dashboard.data['statistics']['total_assigned_courses'] == 1
    courses = client.get('/api/v1/lecturer/courses/')
    assert courses.status_code == 200
    assert [item['code'] for item in courses.data] == ['CS101']


def test_lecturer_cannot_view_unassigned_course_students(role_users, academic_data):
    _, lecturer_user, _, _, _, _ = role_users
    cs, math, program, semester, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(lecturer_user)
    response = client.get(f'/api/v1/lecturer/students/?course={other_course.id}')
    assert response.status_code == 403


def test_manual_attendance_requires_enrollment(role_users, academic_data):
    _, lecturer_user, lecturer, _, student, _ = role_users
    cs, math, program, semester, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(lecturer_user)
    created = client.post('/api/v1/lecturer/attendance/sessions/', {
        'course_id': course.id,
        'title': 'Week 1',
    })
    assert created.status_code == 201
    session_id = created.data['id']
    saved = client.post('/api/v1/lecturer/attendance/manual/', {
        'session_id': session_id,
        'attendance': [{'student_id': student.id, 'status': 'PRESENT'}],
    }, format='json')
    assert saved.status_code == 200, saved.data
    assert AttendanceRecord.objects.filter(
        session_id=session_id,
        student=student,
        status='PRESENT',
    ).exists()
    confirmed = client.post(
        f'/api/v1/lecturer/attendance/sessions/{session_id}/confirm/'
    )
    assert confirmed.status_code == 200
    assert confirmed.data['is_confirmed'] is True


def test_mock_recognition_job_contract(role_users, academic_data):
    _, lecturer_user, _, _, _, _ = role_users
    cs, math, program, semester, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(lecturer_user)
    created = client.post('/api/v1/lecturer/attendance/sessions/', {
        'course_id': course.id,
        'title': 'Recognition session',
    }, format='json')
    assert created.status_code == 201
    image = SimpleUploadedFile(
        'classroom.jpg',
        b'\xff\xd8\xff\xd9',
        content_type='image/jpeg',
    )
    response = client.post(
        f"/api/v1/recognition/lecturer/attendance/sessions/{created.data['id']}/images/",
        {'images': [image]},
        format='multipart',
    )
    assert response.status_code == 202
    assert response.data['status'] == 'COMPLETED'


def test_department_head_student_detail_is_isolated(role_users, academic_data):
    head, _, _, _, student, _ = role_users
    client = APIClient()
    client.force_authenticate(head)
    own = client.get(f'/api/v1/department-head/students/{student.id}/')
    assert own.status_code == 200
    assert own.data['university_id'] == 'DBUSTUDROLE1'

    cs, math, *_ = academic_data
    other_user = User.objects.create_user(
        university_id='DBUSTUDROLE3',
        username='student.math2',
        password='StudentPass1234!',
        role='STUDENT',
    )
    other = StudentProfile.objects.create(
        user=other_user,
        student_id=other_user.university_id,
        department='Mathematics',
        department_record=math,
    )
    denied = client.get(f'/api/v1/department-head/students/{other.id}/')
    assert denied.status_code == 404


def test_department_head_course_crud_is_department_scoped(role_users, academic_data):
    head, _, _, _, _, _ = role_users
    cs, math, _, _, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(head)
    created = client.post('/api/v1/department-head/courses/', {
        'code': 'CS202',
        'title': 'Data Structures',
        'credit_hours': 4,
    }, format='json')
    assert created.status_code == 201
    detail = client.get(f'/api/v1/department-head/courses/{created.data["id"]}/')
    assert detail.status_code == 200
    updated = client.patch(
        f'/api/v1/department-head/courses/{created.data["id"]}/',
        {'title': 'Advanced Data Structures'},
        format='json',
    )
    assert updated.status_code == 200
    denied = client.get(f'/api/v1/department-head/courses/{other_course.id}/')
    assert denied.status_code == 404


def test_department_head_assignment_cannot_cross_department(role_users, academic_data):
    head, _, lecturer, _, _, _ = role_users
    cs, math, _, semester, course, other_course = academic_data
    client = APIClient()
    client.force_authenticate(head)
    response = client.post('/api/v1/department-head/assignments/', {
        'lecturer': lecturer.id,
        'course': other_course.id,
        'semester': semester.id,
    }, format='json')
    assert response.status_code == 400


def test_department_head_student_pagination_and_filter(role_users, academic_data):
    head, _, _, _, _, _ = role_users
    client = APIClient()
    client.force_authenticate(head)
    response = client.get('/api/v1/department-head/students/?page=1&page_size=10&account_status=active')
    assert response.status_code == 200
    assert 'count' in response.data
    assert 'results' in response.data


def test_department_head_options_include_search_labels_without_cross_department_profiles(
    role_users, academic_data
):
    head, _, lecturer, _, _, _ = role_users
    cs, math, _, _, _, _ = academic_data
    foreign_lecturer = LecturerProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBULECMISMATCH1',
            username='lecturer.math.mismatch',
            password='LecturerPass1234!',
            role='LECTURER',
        ),
        staff_id='DBULECMISMATCH1',
        department='Computer Science',
        department_record=math,
    )
    foreign_student = StudentProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBUSTUDMISMATCH1',
            username='student.math.mismatch',
            password='StudentPass1234!',
            role='STUDENT',
        ),
        student_id='DBUSTUDMISMATCH1',
        department='Computer Science',
        department_record=math,
    )
    legacy_student = StudentProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBUSTUDLEGACY1',
            username='student.cs.legacy',
            password='StudentPass1234!',
            role='STUDENT',
        ),
        student_id='DBUSTUDLEGACY1',
        department='Computer Science',
    )
    client = APIClient()
    client.force_authenticate(head)

    response = client.get('/api/v1/department-head/options/')

    assert response.status_code == 200
    assert any(item['id'] == lecturer.id and item['university_id'] == lecturer.staff_id
               for item in response.data['lecturers'])
    assert all(item['id'] != foreign_lecturer.id for item in response.data['lecturers'])
    assert any(item['id'] == legacy_student.id for item in response.data['students'])
    assert all(item['id'] != foreign_student.id for item in response.data['students'])


def test_department_head_assignment_rejects_conflicting_legacy_department(
    role_users, academic_data
):
    head, _, _, _, _, _ = role_users
    cs, math, _, semester, course, _ = academic_data
    foreign_lecturer = LecturerProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBULECMISMATCH2',
            username='lecturer.math.conflict',
            password='LecturerPass1234!',
            role='LECTURER',
        ),
        staff_id='DBULECMISMATCH2',
        department=cs.name,
        department_record=math,
    )
    client = APIClient()
    client.force_authenticate(head)

    response = client.post('/api/v1/department-head/assignments/', {
        'lecturer': foreign_lecturer.id,
        'course': course.id,
        'semester': semester.id,
    }, format='json')

    assert response.status_code == 400
    assert not LecturerAssignment.objects.filter(
        lecturer=foreign_lecturer, course=course, semester=semester
    ).exists()


def test_department_head_assignment_list_and_removal_hide_foreign_lecturer(
    role_users, academic_data
):
    head, _, _, _, _, _ = role_users
    cs, math, _, semester, course, _ = academic_data
    foreign_lecturer = LecturerProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBULECMISMATCH3',
            username='lecturer.math.assignment',
            password='LecturerPass1234!',
            role='LECTURER',
        ),
        staff_id='DBULECMISMATCH3',
        department=math.name,
        department_record=math,
    )
    foreign_assignment = LecturerAssignment.objects.create(
        lecturer=foreign_lecturer,
        course=course,
        semester=semester,
        academic_year=semester.academic_year,
    )
    client = APIClient()
    client.force_authenticate(head)

    response = client.get('/api/v1/department-head/assignments/')
    removal = client.delete(
        f'/api/v1/department-head/assignments/{foreign_assignment.id}/'
    )

    assert response.status_code == 200
    assert all(
        item['lecturer_id'] != foreign_lecturer.id
        for item in response.data['results']
    )
    assert removal.status_code == 404
    assert LecturerAssignment.objects.filter(pk=foreign_assignment.id).exists()


def test_department_head_assignment_endpoint_remains_role_protected(
    role_users, academic_data
):
    head, lecturer_user, _, _, _, _ = role_users
    _, _, _, semester, course, _ = academic_data
    client = APIClient()
    payload = {
        'lecturer': 1,
        'course': course.id,
        'semester': semester.id,
    }
    assert client.get('/api/v1/department-head/assignments/').status_code == 401
    client.force_authenticate(lecturer_user)
    assert client.post(
        '/api/v1/department-head/assignments/', payload, format='json'
    ).status_code == 403
    client.force_authenticate(head)
    assert client.delete('/api/v1/department-head/enrollments/').status_code == 405


def test_department_head_can_assign_lecturer_and_duplicate_is_rejected(
    role_users, academic_data
):
    head, _, lecturer, _, _, _ = role_users
    _, _, _, semester, course, _ = academic_data
    new_course = Course.objects.create(
        code='CS203',
        title='Algorithms',
        department=course.department,
        program=course.program,
    )
    wrong_year_course = Course.objects.create(
        code='CS205',
        title='Year validation',
        department=course.department,
        program=course.program,
    )
    client = APIClient()
    client.force_authenticate(head)
    payload = {
        'lecturer': lecturer.id,
        'course': new_course.id,
        'semester': semester.id,
        'academic_year': semester.academic_year,
    }

    created = client.post(
        '/api/v1/department-head/assignments/', payload, format='json'
    )
    duplicate = client.post(
        '/api/v1/department-head/assignments/', payload, format='json'
    )
    wrong_year = client.post(
        '/api/v1/department-head/assignments/',
        {**payload, 'course': wrong_year_course.id, 'academic_year': '2024/2025'},
        format='json',
    )
    listed = client.get(
        '/api/v1/department-head/assignments/?search=Algorithms'
    )
    malformed_id = client.post(
        '/api/v1/department-head/assignments/',
        {**payload, 'lecturer': 'DBU1234'},
        format='json',
    )
    malformed_filter = client.get(
        '/api/v1/department-head/assignments/?course=CS101'
    )

    assert created.status_code == 201
    assert duplicate.status_code == 400
    assert wrong_year.status_code == 400
    assert malformed_id.status_code == 400
    assert malformed_filter.status_code == 400
    assert listed.status_code == 200
    assert listed.data['count'] == 1
    assert listed.data['results'][0]['course_title'] == 'Algorithms'
    assert listed.data['results'][0]['lecturer_university_id'] == lecturer.staff_id


def test_department_head_enrollment_create_duplicate_and_search(
    role_users, academic_data
):
    head, _, _, _, _, _ = role_users
    cs, _, program, semester, course, _ = academic_data
    student_user = User.objects.create_user(
        university_id='DBUSTUDENROLL1',
        username='student.enrollment',
        password='StudentPass1234!',
        role='STUDENT',
    )
    student = StudentProfile.objects.create(
        user=student_user,
        student_id=student_user.university_id,
        department=cs.name,
        department_record=cs,
        program=program,
    )
    client = APIClient()
    client.force_authenticate(head)
    payload = {
        'student': student.id,
        'course': course.id,
        'semester': semester.id,
    }

    created = client.post(
        '/api/v1/department-head/enrollments/', payload, format='json'
    )
    duplicate = client.post(
        '/api/v1/department-head/enrollments/', payload, format='json'
    )
    listed = client.get(
        '/api/v1/department-head/enrollments/?search=DBUSTUDENROLL1'
    )
    malformed_id = client.post(
        '/api/v1/department-head/enrollments/',
        {**payload, 'student': 'DBUSTUDENROLL1'},
        format='json',
    )
    malformed_filter = client.get(
        '/api/v1/department-head/enrollments/?student=DBUSTUDENROLL1'
    )

    assert created.status_code == 201
    assert duplicate.status_code == 400
    assert malformed_id.status_code == 400
    assert malformed_filter.status_code == 400
    assert listed.status_code == 200
    assert listed.data['count'] == 1
    assert listed.data['results'][0]['student_university_id'] == 'DBUSTUDENROLL1'
    assert listed.data['results'][0]['course_code'] == course.code
    assert listed.data['results'][0]['academic_year'] == semester.academic_year


def test_department_head_enrollment_rejects_foreign_and_ineligible_records(
    role_users, academic_data
):
    head, _, _, _, student, _ = role_users
    cs, math, program, semester, course, other_course = academic_data
    student.program = program
    student.save(update_fields=['program'])
    foreign_student_user = User.objects.create_user(
        university_id='DBUSTUDFOREIGN1',
        username='student.foreign.enrollment',
        password='StudentPass1234!',
        role='STUDENT',
    )
    foreign_student = StudentProfile.objects.create(
        user=foreign_student_user,
        student_id=foreign_student_user.university_id,
        department=math.name,
        department_record=math,
    )
    suspended_student = StudentProfile.objects.create(
        user=User.objects.create_user(
            university_id='DBUSTUDSUSPEND1',
            username='student.suspended.enrollment',
            password='StudentPass1234!',
            role='STUDENT',
        ),
        student_id='DBUSTUDSUSPEND1',
        department=cs.name,
        department_record=cs,
        status='SUSPENDED',
    )
    wrong_year_course = Course.objects.create(
        code='CS204',
        title='Year validation',
        department=cs,
    )
    alternative_program = Program.objects.create(
        name='BSc Applied Computing',
        code='BSAC',
        department=cs,
    )
    alternative_course = Course.objects.create(
        code='CS206',
        title='Alternative program course',
        department=cs,
        program=alternative_program,
    )
    completed_semester = Semester.objects.create(
        name='Completed semester',
        academic_year='2024/2025',
        start_date=datetime.date(2024, 9, 1),
        end_date=datetime.date(2025, 1, 31),
        status='COMPLETED',
    )
    client = APIClient()
    client.force_authenticate(head)

    foreign_student_response = client.post(
        '/api/v1/department-head/enrollments/',
        {'student': foreign_student.id, 'course': course.id, 'semester': semester.id},
        format='json',
    )
    foreign_course_response = client.post(
        '/api/v1/department-head/enrollments/',
        {'student': student.id, 'course': other_course.id, 'semester': semester.id},
        format='json',
    )
    suspended_response = client.post(
        '/api/v1/department-head/enrollments/',
        {'student': suspended_student.id, 'course': course.id, 'semester': semester.id},
        format='json',
    )
    wrong_year_response = client.post(
        '/api/v1/department-head/enrollments/',
        {
            'student': student.id,
            'course': wrong_year_course.id,
            'semester': semester.id,
            'academic_year': '2024/2025',
        },
        format='json',
    )
    completed_semester_response = client.post(
        '/api/v1/department-head/enrollments/',
        {
            'student': student.id,
            'course': wrong_year_course.id,
            'semester': completed_semester.id,
        },
        format='json',
    )
    wrong_program_response = client.post(
        '/api/v1/department-head/enrollments/',
        {
            'student': student.id,
            'course': alternative_course.id,
            'semester': semester.id,
        },
        format='json',
    )

    assert foreign_student_response.status_code == 400
    assert foreign_course_response.status_code == 400
    assert suspended_response.status_code == 400
    assert wrong_year_response.status_code == 400
    assert completed_semester_response.status_code == 400
    assert wrong_program_response.status_code == 400


def test_department_head_enrollment_endpoint_requires_department_head(
    role_users, academic_data
):
    head, lecturer_user, _, student_user, _, _ = role_users
    client = APIClient()
    assert client.get('/api/v1/department-head/enrollments/').status_code == 401
    client.force_authenticate(lecturer_user)
    assert client.get('/api/v1/department-head/enrollments/').status_code == 403
    client.force_authenticate(student_user)
    assert client.post('/api/v1/department-head/enrollments/', {}, format='json').status_code == 403
