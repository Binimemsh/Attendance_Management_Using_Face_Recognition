import datetime
from io import BytesIO

import numpy as np
import pytest
from django.core.files.uploadedfile import SimpleUploadedFile
from PIL import Image
from rest_framework.test import APIClient

from apps.academics.models import (
    Department, Program, Semester, Course, Enrollment, LecturerAssignment
)
from apps.accounts.models import User, LecturerProfile, StudentProfile
from apps.attendance.models import AttendanceSession, AttendanceRecord
from apps.recognition.models import FaceEnrollment, RecognitionJob


@pytest.fixture
def lecturer_capture_env(db):
    dept = Department.objects.create(name='Computer Science', code='CS')
    program = Program.objects.create(name='BSc CS', code='BSCS', department=dept)
    semester = Semester.objects.create(
        name='Semester 1',
        academic_year='2026/2027',
        start_date=datetime.date(2026, 9, 1),
        end_date=datetime.date(2027, 1, 31),
        status='ACTIVE',
        is_current=True,
    )
    course = Course.objects.create(code='CS301', title='Computer Vision', department=dept, program=program)
    other_course = Course.objects.create(code='CS302', title='Databases', department=dept, program=program)

    lect_user = User.objects.create_user(
        university_id='DBULECCAP1', username='DBULECCAP1',
        password='LecturerPass1234!', role='LECTURER',
        first_name='Abebe', last_name='Kebede',
    )
    lecturer = LecturerProfile.objects.create(user=lect_user, staff_id='DBULECCAP1', department='Computer Science')

    other_lect_user = User.objects.create_user(
        university_id='DBULECCAP2', username='DBULECCAP2',
        password='LecturerPass1234!', role='LECTURER',
    )
    LecturerProfile.objects.create(user=other_lect_user, staff_id='DBULECCAP2', department='Computer Science')

    stud_user = User.objects.create_user(
        university_id='DBUSTUDCAP1', username='DBUSTUDCAP1',
        password='StudentPass1234!', role='STUDENT',
        first_name='Dawit', last_name='Haile',
    )
    student = StudentProfile.objects.create(
        user=stud_user, student_id='DBUSTUDCAP1', department='Computer Science',
        department_record=dept, program=program,
    )

    LecturerAssignment.objects.create(
        lecturer=lecturer, course=course, semester=semester, academic_year=semester.academic_year, status='ASSIGNED'
    )
    Enrollment.objects.create(
        student=student, course=course, semester=semester, academic_year=semester.academic_year, status='ENROLLED'
    )
    return {
        'course': course,
        'other_course': other_course,
        'semester': semester,
        'lect_user': lect_user,
        'other_lect_user': other_lect_user,
        'lecturer': lecturer,
        'stud_user': stud_user,
        'student': student,
    }


def _jpeg_bytes(color=(128, 128, 128)):
    buf = BytesIO()
    Image.new('RGB', (112, 112), color).save(buf, format='JPEG')
    return buf.getvalue()


def test_session_detail_returns_enrolled_roster_and_prevents_other_lecturer(lecturer_capture_env):
    env = lecturer_capture_env
    client = APIClient()
    client.force_authenticate(env['lect_user'])

    created = client.post('/api/v1/lecturer/attendance/sessions/', {
        'course_id': env['course'].id,
        'title': 'Lecture 1',
    }, format='json')
    assert created.status_code == 201
    session_id = created.data['id']

    filtered = client.get(f"/api/v1/lecturer/attendance/sessions/?course_id={env['course'].id}")
    assert filtered.status_code == 200
    assert len(filtered.data) == 1

    detail = client.get(f'/api/v1/lecturer/attendance/sessions/{session_id}/')
    assert detail.status_code == 200
    assert detail.data['summary']['total_enrolled'] == 1
    assert detail.data['summary']['unmarked'] == 1
    assert detail.data['students'][0]['university_id'] == 'DBUSTUDCAP1'

    # Other lecturer cannot view session detail
    other_client = APIClient()
    other_client.force_authenticate(env['other_lect_user'])
    denied = other_client.get(f'/api/v1/lecturer/attendance/sessions/{session_id}/')
    assert denied.status_code == 404


def test_mock_recognition_labels_simulated_and_supports_face_method_manual_save(lecturer_capture_env):
    env = lecturer_capture_env
    client = APIClient()
    client.force_authenticate(env['lect_user'])

    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Mock Lab',
    )
    img = SimpleUploadedFile('class1.jpg', _jpeg_bytes(), content_type='image/jpeg')
    rec = client.post(
        f'/api/v1/recognition/lecturer/attendance/sessions/{session.id}/images/',
        {'images': [img], 'provider': 'mock'},
        format='multipart',
    )
    assert rec.status_code == 202
    assert rec.data['results']['is_simulated'] is True
    assert len(rec.data['results']['results']) == 1
    assert rec.data['results']['results'][0]['is_simulated'] is True
    # Must NOT auto-create attendance records
    assert AttendanceRecord.objects.filter(session=session).count() == 0

    saved = client.post('/api/v1/lecturer/attendance/manual/', {
        'session_id': session.id,
        'attendance': [{
            'student_id': env['student'].id,
            'status': 'PRESENT',
            'recording_method': 'FACE_RECOGNITION',
        }],
    }, format='json')
    assert saved.status_code == 200
    record = AttendanceRecord.objects.get(session=session, student=env['student'])
    assert record.recording_method == 'FACE_RECOGNITION'


def test_local_python_recognition_provider_matches_verified_face_model(lecturer_capture_env):
    env = lecturer_capture_env
    # Enrollment and attendance must embed the same face-only crop.
    from apps.recognition.facenet import FACE_MODEL_VERSION, FaceEmbeddingInference
    from apps.recognition.services import LocalPythonRecognitionProvider

    inference = FaceEmbeddingInference()
    classroom = Image.new('RGB', (240, 320), (110, 140, 170))
    classroom_bytes = BytesIO()
    classroom.save(classroom_bytes, format='JPEG')
    classroom_bytes.seek(0)
    decoded_classroom = Image.open(classroom_bytes).convert('RGB')
    face_box = [50, 40, 100, 120]
    enrollment_crop = LocalPythonRecognitionProvider._crop_face(decoded_classroom, face_box)
    vec = inference.embed_image(enrollment_crop)
    FaceEnrollment.objects.create(
        student=env['student'],
        status='VERIFIED',
        consent_given=True,
        embedding=vec.astype(np.float32).tobytes(),
        embedding_dimensions=512,
        model_name=FACE_MODEL_VERSION,
        model_threshold=inference.threshold,
    )

    client = APIClient()
    client.force_authenticate(env['lect_user'])
    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Local Model Class',
    )

    img = SimpleUploadedFile(
        'classroom_real.jpg', classroom_bytes.getvalue(), content_type='image/jpeg'
    )
    rec = client.post(
        f'/api/v1/recognition/lecturer/attendance/sessions/{session.id}/images/',
        {'images': [img], 'provider': 'local', 'face_boxes': '{"0": [[50, 40, 100, 120]]}'},
        format='multipart',
    )
    assert rec.status_code == 202, (
        rec.data,
        RecognitionJob.objects.order_by('-created_at').first().error_message,
    )
    payload = rec.data['results']
    assert payload['provider'] == 'local_python'
    assert payload['is_simulated'] is False
    assert payload['processing_summary']['identified'] == 1
    assert payload['results'][0]['student_id'] == env['student'].id
    assert payload['results'][0]['match_status'] == 'MATCHED'
    assert payload['results'][0]['confidence'] >= payload['threshold']


def test_local_recognition_matches_two_students_from_one_classroom_photo(lecturer_capture_env):
    env = lecturer_capture_env
    from apps.recognition.facenet import FACE_MODEL_VERSION, FaceEmbeddingInference
    from apps.recognition.services import LocalPythonRecognitionProvider

    second_user = User.objects.create_user(
        university_id='DBUSTUDCAP2', username='DBUSTUDCAP2',
        password='StudentPass1234!', role='STUDENT',
        first_name='Mekdes', last_name='Tadesse',
    )
    second_student = StudentProfile.objects.create(
        user=second_user, student_id='DBUSTUDCAP2', department='Computer Science',
        department_record=env['student'].department_record, program=env['student'].program,
    )
    Enrollment.objects.create(
        student=second_student, course=env['course'], semester=env['semester'],
        academic_year=env['semester'].academic_year, status='ENROLLED',
    )

    pixels = np.random.RandomState(7).randint(0, 256, (160, 400, 3)).astype(np.uint8)
    classroom = Image.fromarray(pixels, mode='RGB')
    image_buffer = BytesIO()
    classroom.save(image_buffer, format='JPEG')
    image_bytes = image_buffer.getvalue()
    decoded_classroom = Image.open(BytesIO(image_bytes)).convert('RGB')
    face_boxes = [[20, 10, 130, 140], [250, 10, 130, 140]]

    inference = FaceEmbeddingInference()
    for student, box in zip((env['student'], second_student), face_boxes):
        crop = LocalPythonRecognitionProvider._crop_face(decoded_classroom, box)
        embedding = inference.embed_image(crop)
        FaceEnrollment.objects.create(
            student=student,
            status='VERIFIED',
            consent_given=True,
            embedding=embedding.astype(np.float32).tobytes(),
            embedding_dimensions=512,
            model_name=FACE_MODEL_VERSION,
            model_threshold=inference.threshold,
        )

    client = APIClient()
    client.force_authenticate(env['lect_user'])
    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Two Face Class',
    )
    image = SimpleUploadedFile(
        'classroom_two_faces.jpg', image_bytes, content_type='image/jpeg'
    )
    response = client.post(
        f'/api/v1/recognition/lecturer/attendance/sessions/{session.id}/images/',
        {
            'images': [image],
            'provider': 'local',
            'face_boxes': '{"0": [[20, 10, 130, 140], [250, 10, 130, 140]]}',
        },
        format='multipart',
    )

    assert response.status_code == 202, response.data
    payload = response.data['results']
    matched_ids = {item['student_id'] for item in payload['results']}
    assert matched_ids == {env['student'].id, second_student.id}
    assert payload['processing_summary']['identified'] == 2
    assert payload['processing_summary']['total_faces_detected'] == 2
    assert payload['unrecognized_faces'] == []
    assert AttendanceRecord.objects.filter(session=session).count() == 0


def test_local_recognition_accepts_similarity_at_new_37_percent_threshold(
    lecturer_capture_env, tmp_path, monkeypatch,
):
    env = lecturer_capture_env
    from apps.recognition.facenet import FACE_MODEL_VERSION
    from apps.recognition.services import LocalPythonRecognitionProvider

    candidate = np.zeros(512, dtype=np.float32)
    candidate[0] = 1.0
    template = np.zeros(512, dtype=np.float32)
    template[0] = 0.38
    template[1] = np.sqrt(1.0 - 0.38 ** 2)

    class FixedInference:
        threshold = 0.37
        model_version = FACE_MODEL_VERSION

        @staticmethod
        def embed_batch(images):
            return np.repeat(candidate[None, :], len(images), axis=0)

    monkeypatch.setattr(
        LocalPythonRecognitionProvider,
        '_get_inference',
        classmethod(lambda cls: FixedInference()),
    )
    monkeypatch.setattr(
        LocalPythonRecognitionProvider,
        '_load_enrolled_templates',
        staticmethod(lambda course: [{
            'student_id': env['student'].id,
            'university_id': env['stud_user'].university_id,
            'student_name': 'Dawit Haile',
            'vectors': [template],
        }]),
    )

    image_path = tmp_path / 'classroom.jpg'
    Image.new('RGB', (112, 112), (100, 120, 140)).save(image_path)
    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Lower Threshold Class',
    )

    result = LocalPythonRecognitionProvider().recognize(session, [str(image_path)])

    assert result['threshold'] == 0.37
    assert result['processing_summary']['identified'] == 1
    assert result['results'][0]['confidence'] == 0.38


def test_legacy_face_enrollment_is_excluded_and_can_be_refreshed(lecturer_capture_env):
    env = lecturer_capture_env
    from apps.recognition.facenet import FaceEmbeddingInference

    inference = FaceEmbeddingInference()
    embedding = inference.embed_image(Image.open(BytesIO(_jpeg_bytes((110, 140, 170)))))
    enrollment = FaceEnrollment.objects.create(
        student=env['student'],
        status='VERIFIED',
        consent_given=True,
        embedding=embedding.astype(np.float32).tobytes(),
        embedding_dimensions=512,
        model_name='face_model.pt',
        model_threshold=inference.threshold,
    )

    client = APIClient()
    client.force_authenticate(env['lect_user'])
    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Legacy Enrollment Class',
    )
    image = SimpleUploadedFile(
        'classroom_legacy.jpg', _jpeg_bytes((110, 140, 170)), content_type='image/jpeg'
    )
    response = client.post(
        f'/api/v1/recognition/lecturer/attendance/sessions/{session.id}/images/',
        {'images': [image], 'provider': 'local', 'face_boxes': '{"0": [[0, 0, 112, 112]]}'},
        format='multipart',
    )

    assert response.status_code == 202, (
        response.data,
        RecognitionJob.objects.order_by('-created_at').first().error_message,
    )
    assert response.data['results']['processing_summary']['identified'] == 0
    assert response.data['results']['processing_summary']['stale_enrollment_count'] == 1
    assert 'must re-enroll and be verified' in response.data['results']['disclaimer']
    assert response.data['results']['unrecognized_faces'][0]['best_candidate'] is None

    client.force_authenticate(env['stud_user'])
    status_response = client.get('/api/v1/recognition/enrollment/status/')
    assert status_response.data['refresh_required'] is True
    start_response = client.post(
        '/api/v1/recognition/enrollment/start/', {'consent': True}, format='json'
    )
    assert start_response.status_code == 201
    enrollment.refresh_from_db()
    assert enrollment.status == 'NOT_REGISTERED'
    assert enrollment.embedding is None
    assert enrollment.model_name == ''


def test_below_threshold_face_reports_closest_candidate_without_marking_attendance(
    lecturer_capture_env,
):
    env = lecturer_capture_env
    from apps.recognition.facenet import FACE_MODEL_VERSION, FaceEmbeddingInference

    inference = FaceEmbeddingInference()
    enrolled_image = Image.new('RGB', (112, 112), (110, 140, 170))
    embedding = inference.embed_image(enrolled_image)
    FaceEnrollment.objects.create(
        student=env['student'],
        status='VERIFIED',
        consent_given=True,
        embedding=embedding.astype(np.float32).tobytes(),
        embedding_dimensions=512,
        model_name=FACE_MODEL_VERSION,
        model_threshold=inference.threshold,
    )

    client = APIClient()
    client.force_authenticate(env['lect_user'])
    session = AttendanceSession.objects.create(
        course=env['course'], lecturer=env['lecturer'], semester=env['semester'],
        academic_year=env['semester'].academic_year, title='Uncertain Face Class',
    )
    image = SimpleUploadedFile(
        'unmatched.jpg', _jpeg_bytes((255, 0, 0)), content_type='image/jpeg'
    )
    response = client.post(
        f'/api/v1/recognition/lecturer/attendance/sessions/{session.id}/images/',
        {'images': [image], 'provider': 'local', 'face_boxes': '{"0": [[0, 0, 112, 112]]}'},
        format='multipart',
    )

    assert response.status_code == 202, response.data
    assert response.data['results']['processing_summary']['identified'] == 0
    unmatched = response.data['results']['unrecognized_faces'][0]
    assert unmatched['best_candidate']['student_id'] == env['student'].id
    assert unmatched['best_similarity'] < unmatched['threshold']
    assert AttendanceRecord.objects.filter(session=session).count() == 0
