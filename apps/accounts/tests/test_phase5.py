import pytest
from rest_framework.test import APIClient
from apps.accounts.models import (
    User, StudentProfile, StudentNotification
)
from apps.academics.models import Department, Course, Semester, Enrollment


@pytest.fixture
def students(db):
    first = User.objects.create_user(
        university_id='DBUSTUDENT1',
        username='DBUSTUDENT1',
        password='StudentPass1234!',
        role='STUDENT',
        is_active=True,
    )
    second = User.objects.create_user(
        university_id='DBUSTUDENT2',
        username='DBUSTUDENT2',
        password='StudentPass1234!',
        role='STUDENT',
        is_active=True,
    )
    first_profile = StudentProfile.objects.create(
        user=first, student_id='DBUSTUDENT1', department='Computer Science'
    )
    second_profile = StudentProfile.objects.create(
        user=second, student_id='DBUSTUDENT2', department='Computer Science'
    )
    return first, second, first_profile, second_profile


@pytest.fixture
def client():
    return APIClient()


def test_student_dashboard_and_profile_are_student_scoped(client, students):
    first, _, _, _ = students
    client.force_authenticate(first)
    assert client.get('/api/v1/student/dashboard/').status_code == 200
    response = client.get('/api/v1/student/profile/')
    assert response.status_code == 200
    assert response.data['university_id'] == 'DBUSTUDENT1'


def test_student_cannot_change_official_profile_fields(client, students):
    first, _, _, _ = students
    client.force_authenticate(first)
    response = client.patch('/api/v1/student/profile/', {
        'student_id': 'CHANGED',
        'department': 'Other',
        'program': 999,
    })
    assert response.status_code == 400


def test_student_planner_isolated_by_profile(client, students):
    first, second, _, second_profile = students
    other_task = second_profile.planner_tasks.create(title='Private task')
    client.force_authenticate(first)
    created = client.post('/api/v1/student/planner/', {
        'title': 'Study',
        'category': 'STUDY',
        'priority': 'HIGH',
        'status': 'PENDING',
    })
    assert created.status_code == 201
    assert client.get(f'/api/v1/student/planner/{other_task.id}/').status_code == 404


def test_student_sees_only_enrolled_courses(client, students, db):
    first, _, first_profile, _ = students
    department = Department.objects.create(name='Computer Science', code='CS')
    course = Course.objects.create(code='CS101', title='Intro', department=department)
    semester = Semester.objects.create(
        name='Semester 1',
        academic_year='2025/2026',
        start_date='2025-09-01',
        end_date='2026-01-31',
    )
    Enrollment.objects.create(
        student=first_profile,
        course=course,
        semester=semester,
        academic_year='2025/2026',
    )
    client.force_authenticate(first)
    response = client.get('/api/v1/student/courses/')
    assert response.status_code == 200
    assert any(item['course_id'] == course.id for item in response.data)

    unregistered = Course.objects.create(
        code='CS999', title='Private', department=department
    )
    assert client.get(
        f'/api/v1/student/courses/{unregistered.id}/'
    ).status_code == 404


def test_student_notification_isolated_by_profile(client, students):
    first, second, first_profile, second_profile = students
    own = StudentNotification.objects.create(
        student=first_profile, title='Own notification'
    )
    other = StudentNotification.objects.create(
        student=second_profile, title='Other notification'
    )
    client.force_authenticate(first)
    assert client.get(f'/api/v1/student/notifications/{own.id}/').status_code == 200
    assert client.get(f'/api/v1/student/notifications/{other.id}/').status_code == 404


def test_face_enrollment_requires_consent_and_cross_student_status(client, students):
    first, second, _, second_profile = students

    client.force_authenticate(first)
    assert client.post(
        '/api/v1/recognition/enrollment/start/',
        {'consent': False},
        format='json'
    ).status_code == 400

    assert client.post(
        '/api/v1/recognition/enrollment/start/',
        {'consent': True},
        format='json'
    ).status_code == 201

    status_response = client.get('/api/v1/recognition/enrollment/status/')
    assert status_response.status_code == 200
    assert status_response.data['status'] == 'NOT_REGISTERED'

    client.force_authenticate(second)
    assert client.get('/api/v1/recognition/enrollment/status/').status_code == 200
