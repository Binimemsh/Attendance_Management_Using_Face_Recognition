"""
Phase 2 Backend Tests — Academics & Admin Module
Run: .venv\Scripts\python.exe -m pytest apps/academics/tests/ apps/audit/tests/ -v
"""
import pytest
from django.urls import reverse
from rest_framework.test import APIClient
from apps.accounts.models import (
    User, StudentProfile, LecturerProfile, DepartmentHeadProfile, AdminProfile
)
from apps.academics.models import (
    Department, Program, Semester, Course, Classroom,
    ClassSchedule, Enrollment, LecturerAssignment
)
from apps.audit.models import AuditLog

import datetime


# ─────────────── Fixtures ─────────────────────────────────────────────────────

@pytest.fixture
def api_client():
    return APIClient()


@pytest.fixture
def admin_user(db):
    user = User.objects.create_user(
        university_id='DBUADM001',
        username='DBUADM001',
        password='AdminPass1234!',
        role='ADMIN',
        is_active=True,
    )
    AdminProfile.objects.create(user=user, admin_id='DBUADM001')
    return user


@pytest.fixture
def lecturer_user(db):
    user = User.objects.create_user(
        university_id='DBULEC001',
        username='DBULEC001',
        password='LecturerPass1234!',
        role='LECTURER',
        is_active=True,
    )
    lp = LecturerProfile.objects.create(user=user, staff_id='DBULEC001', department='CS')
    return user


@pytest.fixture
def student_user(db):
    user = User.objects.create_user(
        university_id='DBUSTUD001',
        username='DBUSTUD001',
        password='StudentPass1234!',
        role='STUDENT',
        is_active=True,
    )
    StudentProfile.objects.create(user=user, student_id='DBUSTUD001', department='CS')
    return user


@pytest.fixture
def admin_client(api_client, admin_user):
    api_client.force_authenticate(user=admin_user)
    return api_client


@pytest.fixture
def student_client(api_client, student_user):
    api_client.force_authenticate(user=student_user)
    return api_client


@pytest.fixture
def dept(db):
    return Department.objects.create(name='Computer Science', code='CS', status='ACTIVE')


@pytest.fixture
def program(db, dept):
    return Program.objects.create(name='BSc Computer Science', code='BSCS',
                                   department=dept, degree_level='BACHELOR')


@pytest.fixture
def semester(db):
    return Semester.objects.create(
        name='Semester 1', academic_year='2025/2026',
        start_date=datetime.date(2025, 9, 1),
        end_date=datetime.date(2026, 1, 31),
        status='ACTIVE',
    )


@pytest.fixture
def course(db, dept):
    return Course.objects.create(code='CS101', title='Intro to CS', credit_hours=3,
                                  department=dept, status='ACTIVE')


@pytest.fixture
def classroom(db):
    return Classroom.objects.create(name='A-101', building='Block A', capacity=60)


# ─────────────── Department Tests ─────────────────────────────────────────────

class TestDepartments:
    def test_admin_can_create_department(self, admin_client):
        r = admin_client.post('/api/v1/academics/departments/', {
            'name': 'Mathematics', 'code': 'MATH', 'status': 'ACTIVE'
        })
        assert r.status_code == 201
        assert isinstance(r.data['id'], int)
        assert Department.objects.filter(code='MATH').exists()
        assert r.data['id'] == Department.objects.get(code='MATH').id

    def test_admin_can_list_departments(self, admin_client, dept):
        r = admin_client.get('/api/v1/academics/departments/')
        assert r.status_code == 200
        assert len(r.data) >= 1

    def test_admin_can_update_department(self, admin_client, dept):
        r = admin_client.patch(f'/api/v1/academics/departments/{dept.id}/', {
            'description': 'Updated description'
        })
        assert r.status_code == 200
        dept.refresh_from_db()
        assert dept.description == 'Updated description'

    def test_admin_can_delete_department(self, admin_client, db):
        d = Department.objects.create(name='Temp Dept', code='TEMP')
        r = admin_client.delete(f'/api/v1/academics/departments/{d.id}/')
        assert r.status_code == 204

    def test_student_cannot_access_departments(self, student_client):
        r = student_client.get('/api/v1/academics/departments/')
        assert r.status_code == 403

    def test_department_audit_log_created(self, admin_client):
        admin_client.post('/api/v1/academics/departments/', {
            'name': 'Physics', 'code': 'PHYS', 'status': 'ACTIVE'
        })
        assert AuditLog.objects.filter(action='DEPARTMENT_CREATED').exists()

    def test_duplicate_code_rejected(self, admin_client, dept):
        r = admin_client.post('/api/v1/academics/departments/', {
            'name': 'Other CS', 'code': 'CS'
        })
        assert r.status_code == 400


# ─────────────── Program Tests ────────────────────────────────────────────────

class TestPrograms:
    def test_admin_can_create_program(self, admin_client, dept):
        r = admin_client.post('/api/v1/academics/programs/', {
            'name': 'BSc IT', 'code': 'BSIT', 'department': dept.id,
            'degree_level': 'BACHELOR', 'duration_years': 4
        })
        assert r.status_code == 201

    def test_program_requires_valid_department(self, admin_client):
        r = admin_client.post('/api/v1/academics/programs/', {
            'name': 'Test', 'code': 'TST', 'department': 9999,
            'degree_level': 'BACHELOR'
        })
        assert r.status_code == 400

    def test_admin_can_list_programs(self, admin_client, program):
        r = admin_client.get('/api/v1/academics/programs/')
        assert r.status_code == 200

    def test_filter_programs_by_department(self, admin_client, dept, program):
        r = admin_client.get(f'/api/v1/academics/programs/?department={dept.id}')
        assert r.status_code == 200
        assert len(r.data) >= 1


# ─────────────── Semester Tests ───────────────────────────────────────────────

class TestSemesters:
    def test_admin_can_create_semester(self, admin_client):
        r = admin_client.post('/api/v1/academics/semesters/', {
            'name': 'Semester 2', 'academic_year': '2025/2026',
            'start_date': '2026-02-01', 'end_date': '2026-06-30',
            'status': 'UPCOMING'
        })
        assert r.status_code == 201

    def test_end_date_before_start_rejected(self, admin_client):
        r = admin_client.post('/api/v1/academics/semesters/', {
            'name': 'Bad Sem', 'academic_year': '2025/2026',
            'start_date': '2026-06-01', 'end_date': '2026-01-01',
            'status': 'UPCOMING'
        })
        assert r.status_code == 400

    def test_only_one_current_semester(self, admin_client, semester):
        # Mark existing as current, create another current
        semester.is_current = True
        semester.save()
        r = admin_client.post('/api/v1/academics/semesters/', {
            'name': 'New Sem', 'academic_year': '2026/2027',
            'start_date': '2026-09-01', 'end_date': '2027-01-31',
            'status': 'ACTIVE', 'is_current': True,
        })
        assert r.status_code == 201
        # Old semester should no longer be current
        semester.refresh_from_db()
        assert not semester.is_current


# ─────────────── Course Tests ─────────────────────────────────────────────────

class TestCourses:
    def test_admin_can_create_course(self, admin_client, dept):
        r = admin_client.post('/api/v1/academics/courses/', {
            'code': 'CS999', 'title': 'Advanced Test', 'credit_hours': 3,
            'department': dept.id, 'status': 'ACTIVE'
        })
        assert r.status_code == 201

    def test_duplicate_course_code_rejected(self, admin_client, course):
        r = admin_client.post('/api/v1/academics/courses/', {
            'code': 'CS101', 'title': 'Duplicate'
        })
        assert r.status_code == 400

    def test_filter_by_department(self, admin_client, dept, course):
        r = admin_client.get(f'/api/v1/academics/courses/?department={dept.id}')
        assert r.status_code == 200
        assert len(r.data) >= 1

    def test_search_by_code(self, admin_client, course):
        r = admin_client.get('/api/v1/academics/courses/?search=CS101')
        assert r.status_code == 200
        assert len(r.data) >= 1


# ─────────────── Classroom Tests ──────────────────────────────────────────────

class TestClassrooms:
    def test_admin_can_create_classroom(self, admin_client):
        r = admin_client.post('/api/v1/academics/classrooms/', {
            'name': 'B-201', 'building': 'Block B',
            'capacity': 80, 'room_type': 'LECTURE'
        })
        assert r.status_code == 201

    def test_admin_can_list_classrooms(self, admin_client, classroom):
        r = admin_client.get('/api/v1/academics/classrooms/')
        assert r.status_code == 200


# ─────────────── ClassSchedule Tests ─────────────────────────────────────────

class TestSchedules:
    def test_admin_can_create_schedule(self, admin_client, course, classroom, semester, lecturer_user):
        lecturer_profile = lecturer_user.lecturer_profile
        r = admin_client.post('/api/v1/academics/schedules/', {
            'course': course.id,
            'lecturer': lecturer_profile.id,
            'classroom': classroom.id,
            'semester': semester.id,
            'academic_year': '2025/2026',
            'day_of_week': 'MON',
            'start_time': '08:00',
            'end_time': '10:00',
        })
        assert r.status_code == 201

    def test_schedule_time_conflict_lecturer_rejected(self, admin_client, course, classroom, semester, lecturer_user, db):
        from django.core.exceptions import ValidationError as DjangoValidationError
        lecturer_profile = lecturer_user.lecturer_profile
        # Create first schedule directly
        ClassSchedule.objects.create(
            course=course, lecturer=lecturer_profile, classroom=classroom,
            semester=semester, academic_year='2025/2026',
            day_of_week='TUE', start_time=datetime.time(8, 0), end_time=datetime.time(10, 0)
        )
        # Create another course/classroom
        course2 = Course.objects.create(code='CS200', title='Course 2')
        classroom2 = Classroom.objects.create(name='C-101', building='Block C', capacity=40)
        # Conflict: same lecturer, same day/time overlap — validate at model level
        conflict = ClassSchedule(
            course=course2, lecturer=lecturer_profile, classroom=classroom2,
            semester=semester, academic_year='2025/2026',
            day_of_week='TUE',
            start_time=datetime.time(9, 0), end_time=datetime.time(11, 0),
        )
        with pytest.raises(DjangoValidationError):
            conflict.clean()

    def test_end_time_before_start_rejected(self, admin_client, course, classroom, semester, lecturer_user):
        lecturer_profile = lecturer_user.lecturer_profile
        r = admin_client.post('/api/v1/academics/schedules/', {
            'course': course.id,
            'lecturer': lecturer_profile.id,
            'classroom': classroom.id,
            'semester': semester.id,
            'academic_year': '2025/2026',
            'day_of_week': 'WED',
            'start_time': '12:00',
            'end_time': '10:00',
        })
        assert r.status_code == 400


# ─────────────── Enrollment Tests ─────────────────────────────────────────────

class TestEnrollments:
    def test_admin_can_enroll_student(self, admin_client, student_user, course, semester):
        sp = student_user.student_profile
        r = admin_client.post('/api/v1/academics/enrollments/', {
            'student': sp.id,
            'course': course.id,
            'semester': semester.id,
            'academic_year': '2025/2026',
        })
        assert r.status_code == 201

    def test_duplicate_enrollment_rejected(self, admin_client, student_user, course, semester, db):
        sp = student_user.student_profile
        Enrollment.objects.create(
            student=sp, course=course, semester=semester, academic_year='2025/2026'
        )
        r = admin_client.post('/api/v1/academics/enrollments/', {
            'student': sp.id,
            'course': course.id,
            'semester': semester.id,
            'academic_year': '2025/2026',
        })
        assert r.status_code == 400

    def test_enrollment_audit_log_created(self, admin_client, student_user, course, semester):
        sp = student_user.student_profile
        admin_client.post('/api/v1/academics/enrollments/', {
            'student': sp.id, 'course': course.id,
            'semester': semester.id, 'academic_year': '2025/2026',
        })
        assert AuditLog.objects.filter(action='STUDENT_ENROLLED').exists()


# ─────────────── LecturerAssignment Tests ────────────────────────────────────

class TestLecturerAssignments:
    def test_admin_can_assign_lecturer(self, admin_client, lecturer_user, course, semester):
        lp = lecturer_user.lecturer_profile
        r = admin_client.post('/api/v1/academics/assignments/', {
            'lecturer': lp.id, 'course': course.id,
            'semester': semester.id, 'academic_year': '2025/2026',
        })
        assert r.status_code == 201

    def test_duplicate_assignment_rejected(self, admin_client, lecturer_user, course, semester, db):
        lp = lecturer_user.lecturer_profile
        LecturerAssignment.objects.create(
            lecturer=lp, course=course, semester=semester, academic_year='2025/2026'
        )
        r = admin_client.post('/api/v1/academics/assignments/', {
            'lecturer': lp.id, 'course': course.id,
            'semester': semester.id, 'academic_year': '2025/2026',
        })
        assert r.status_code == 400


# ─────────────── Admin User Management Tests ─────────────────────────────────

class TestAdminUserManagement:
    def test_admin_can_create_supported_roles(self, admin_client, dept):
        for role, suffix in (
            ('STUDENT', 'ROLESTU001'),
            ('LECTURER', 'ROLELEC001'),
            ('DEPARTMENT_HEAD', 'ROLEHEAD01'),
        ):
            body = {
                'university_id': 'DBU' + suffix,
                'role': role,
                'department_id': dept.id,
            }
            r = admin_client.post('/api/v1/admin/users/', body)
            assert r.status_code == 201

    def test_admin_can_create_department_head(self, admin_client, dept):
        r = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUHEAD001',
            'email': 'head@dbu.edu.et',
            'first_name': 'Department',
            'last_name': 'Head',
            'role': 'DEPARTMENT_HEAD',
            'department_id': dept.id,
        })
        assert r.status_code == 201
        head = User.objects.get(university_id='DBUHEAD001')
        assert head.role == 'DEPARTMENT_HEAD'
        assert DepartmentHeadProfile.objects.get(user=head).department_id == dept.id

    def test_department_head_requires_department(self, admin_client):
        r = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUHEAD002',
            'role': 'DEPARTMENT_HEAD',
        })
        assert r.status_code == 400

    def test_department_head_cannot_access_admin_endpoints(self, db, dept):
        head = User.objects.create_user(
            university_id='DBUHEAD003', username='DBUHEAD003',
            password='HeadPass1234!', role='DEPARTMENT_HEAD'
        )
        DepartmentHeadProfile.objects.create(
            user=head, head_id=head.university_id, department=dept
        )
        client = APIClient()
        client.force_authenticate(user=head)
        r = client.get('/api/v1/admin/users/')
        assert r.status_code == 403

    def test_department_head_cannot_reassign_department(self, db, dept):
        head = User.objects.create_user(
            university_id='DBUHEAD004', username='DBUHEAD004',
            password='HeadPass1234!', role='DEPARTMENT_HEAD'
        )
        DepartmentHeadProfile.objects.create(
            user=head, head_id=head.university_id, department=dept
        )
        client = APIClient()
        client.force_authenticate(user=head)
        r = client.patch(f'/api/v1/admin/users/{head.id}/', {'department_id': dept.id})
        assert r.status_code == 403

    def test_admin_can_list_users(self, admin_client, student_user):
        r = admin_client.get('/api/v1/admin/users/')
        assert r.status_code == 200
        assert r.data['count'] >= 1

    def test_admin_lecturer_listing_includes_profile_id(self, admin_client, lecturer_user):
        response = admin_client.get('/api/v1/admin/users/?role=LECTURER')
        assert response.status_code == 200
        lecturer = next(
            user for user in response.data['results']
            if user['id'] == lecturer_user.id
        )
        assert lecturer['lecturer_profile']['id'] == lecturer_user.lecturer_profile.id

    def test_filter_users_by_role(self, admin_client, student_user, lecturer_user):
        r = admin_client.get('/api/v1/admin/users/?role=STUDENT')
        assert r.status_code == 200
        for u in r.data['results']:
            assert u['role'] == 'STUDENT'

    def test_search_users(self, admin_client, student_user):
        r = admin_client.get(f'/api/v1/admin/users/?search={student_user.university_id}')
        assert r.status_code == 200
        assert r.data['count'] >= 1

    def test_admin_can_provision_student(self, admin_client, db):
        r = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUNEW001',
            'email': 'new@dbu.edu.et',
            'first_name': 'New',
            'last_name': 'Student',
            'role': 'STUDENT',
            'department': 'Engineering',
        })
        assert r.status_code == 201
        assert 'temporary_password' in r.data
        assert AuditLog.objects.filter(action='ACCOUNT_CREATED').exists()

    def test_admin_can_get_user_detail(self, admin_client, student_user):
        r = admin_client.get(f'/api/v1/admin/users/{student_user.id}/')
        assert r.status_code == 200
        assert r.data['university_id'] == student_user.university_id

    def test_admin_can_deactivate_user(self, admin_client, student_user):
        r = admin_client.post(f'/api/v1/admin/users/{student_user.id}/deactivate/')
        assert r.status_code == 200
        student_user.refresh_from_db()
        assert not student_user.is_active
        assert AuditLog.objects.filter(action='ACCOUNT_DEACTIVATED').exists()

    def test_admin_can_activate_user(self, admin_client, student_user):
        student_user.is_active = False
        student_user.save()
        r = admin_client.post(f'/api/v1/admin/users/{student_user.id}/activate/')
        assert r.status_code == 200
        student_user.refresh_from_db()
        assert student_user.is_active

    def test_admin_cannot_deactivate_self(self, admin_client, admin_user):
        r = admin_client.post(f'/api/v1/admin/users/{admin_user.id}/deactivate/')
        assert r.status_code == 400

    def test_admin_can_reset_password(self, admin_client, student_user):
        r = admin_client.post(f'/api/v1/admin/users/{student_user.id}/reset-password/')
        assert r.status_code == 200
        assert 'temporary_password' in r.data
        student_user.refresh_from_db()
        assert student_user.must_change_password
        assert AuditLog.objects.filter(action='PASSWORD_RESET_BY_ADMIN').exists()

    def test_student_cannot_access_admin_users(self, student_client):
        r = student_client.get('/api/v1/admin/users/')
        assert r.status_code == 403

    def test_admin_patch_user_fields(self, admin_client, student_user):
        r = admin_client.patch(f'/api/v1/admin/users/{student_user.id}/', {
            'first_name': 'Updated', 'last_name': 'Name'
        })
        assert r.status_code == 200
        student_user.refresh_from_db()
        assert student_user.first_name == 'Updated'

    def test_provisioning_rejects_invalid_role_and_department_program_pairs(
            self, admin_client, dept, program):
        invalid_role = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUROLEBAD1',
            'role': 'INSTRUCTOR',
        })
        assert invalid_role.status_code == 400

        invalid_department = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUDEPTBAD1',
            'role': 'STUDENT',
            'department_id': 999999,
        })
        assert invalid_department.status_code == 400

        other_department = Department.objects.create(
            name='Information Technology', code='IT', status='ACTIVE'
        )
        other_program = Program.objects.create(
            name='BSc IT', code='BSIT', department=other_department,
            degree_level='BACHELOR'
        )
        mismatched_program = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUPROGBAD1',
            'role': 'STUDENT',
            'department_id': dept.id,
            'program_id': other_program.id,
        })
        assert mismatched_program.status_code == 400

        non_student_program = admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUPROGBAD2',
            'role': 'LECTURER',
            'department_id': dept.id,
            'program_id': program.id,
        })
        assert non_student_program.status_code == 400

    def test_user_listing_combines_search_filters_and_pagination(
            self, admin_client, student_user, dept, program):
        student_user.first_name = 'Grace'
        student_user.last_name = 'Hopper'
        student_user.save(update_fields=['first_name', 'last_name'])
        profile = student_user.student_profile
        profile.department_record = dept
        profile.program = program
        profile.save(update_fields=['department_record', 'program'])

        filtered = admin_client.get(
            '/api/v1/admin/users/?search=Grace%20Hopper&role=STUDENT'
            f'&department={dept.id}&program={program.id}&is_active=true'
            '&page=1&page_size=1'
        )
        assert filtered.status_code == 200
        assert filtered.data['count'] == 1
        result = filtered.data['results'][0]
        assert result['department_name'] == dept.name
        assert result['program_name'] == program.name

        admin_client.post('/api/v1/admin/users/', {
            'university_id': 'DBUPAGE001',
            'first_name': 'Page',
            'last_name': 'Two',
            'role': 'STUDENT',
            'department_id': dept.id,
        })
        first_page = admin_client.get(
            '/api/v1/admin/users/?role=STUDENT&page=1&page_size=1'
        )
        second_page = admin_client.get(
            '/api/v1/admin/users/?role=STUDENT&page=2&page_size=1'
        )
        assert first_page.status_code == second_page.status_code == 200
        assert first_page.data['count'] >= 2
        assert first_page.data['results'][0]['id'] != second_page.data['results'][0]['id']

    def test_patch_rejects_department_that_conflicts_with_existing_program(
            self, admin_client, student_user, dept, program):
        profile = student_user.student_profile
        profile.department_record = dept
        profile.program = program
        profile.save(update_fields=['department_record', 'program'])
        other_department = Department.objects.create(
            name='Information Systems', code='IS', status='ACTIVE'
        )

        response = admin_client.patch(
            f'/api/v1/admin/users/{student_user.id}/',
            {'department_id': other_department.id},
            format='json',
        )
        assert response.status_code == 400
        profile.refresh_from_db()
        assert profile.department_record_id == dept.id


# ─────────────── Dashboard Stats Tests ───────────────────────────────────────

class TestDashboardStats:
    def test_admin_can_get_stats(self, admin_client, student_user, lecturer_user, dept, course):
        r = admin_client.get('/api/v1/admin/dashboard/stats/')
        assert r.status_code == 200
        data = r.data
        assert data['total_students'] >= 1
        assert data['total_lecturers'] >= 1
        assert data['total_departments'] >= 1
        assert data['total_courses'] >= 1
        assert 'recent_audit_logs' in data

    def test_stats_reflect_real_counts(self, admin_client, db):
        initial = admin_client.get('/api/v1/admin/dashboard/stats/').data['total_departments']
        Department.objects.create(name='New Dept Stats', code='NDS')
        r = admin_client.get('/api/v1/admin/dashboard/stats/')
        assert r.data['total_departments'] == initial + 1

    def test_student_cannot_get_stats(self, student_client):
        r = student_client.get('/api/v1/admin/dashboard/stats/')
        assert r.status_code == 403


# ─────────────── Audit Log Tests ─────────────────────────────────────────────

class TestAuditLogs:
    def test_admin_can_read_audit_logs(self, admin_client, admin_user):
        from apps.audit.models import audit_log as create_audit
        create_audit(admin_user, 'TEST_ACTION')
        r = admin_client.get('/api/v1/audit/logs/')
        assert r.status_code == 200

    def test_audit_logs_are_read_only(self, admin_client):
        r = admin_client.post('/api/v1/audit/logs/', {'action': 'FAKE'})
        assert r.status_code == 405  # Method Not Allowed

    def test_student_cannot_read_audit_logs(self, student_client):
        r = student_client.get('/api/v1/audit/logs/')
        assert r.status_code == 403

    def test_audit_no_password_in_metadata(self, admin_client, db):
        from apps.audit.models import audit_log as create_audit
        create_audit(None, 'SAFE_ACTION', metadata={
            'password': 'secret123',
            'token': 'abc',
            'university_id': 'DBUXXX',
        })
        log = AuditLog.objects.filter(action='SAFE_ACTION').first()
        assert 'password' not in log.metadata
        assert 'token' not in log.metadata
        assert 'university_id' in log.metadata
