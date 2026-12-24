import os
import numpy as np

from django.utils import timezone
from rest_framework import status
from rest_framework.parsers import MultiPartParser, FormParser
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response
from rest_framework.views import APIView

from apps.accounts.permissions import IsStudentRole, IsAdminOrLecturer, IsLecturerRole
from apps.accounts.models import StudentNotification
from apps.audit.models import audit_log
from .models import FaceEnrollment, FaceEnrollmentImage
from .models import RecognitionJob
from apps.attendance.models import AttendanceSession, AttendancePhoto
from apps.academics.models import LecturerAssignment
import json
from .services import get_recognition_provider


class RecognitionProvider:
    """Replaceable provider boundary for mock, HTTP or local inference providers."""

    def generate_embedding(self, image_paths):
        from .facenet import FaceEmbeddingInference

        inference = FaceEmbeddingInference()
        embeddings = inference.embed_batch(image_paths)
        # Each per-image embedding is unit length. Re-normalize the aggregate
        # so enrollment and classroom vectors use the same cosine scale.
        combined = embeddings.mean(axis=0)
        norm = float(np.linalg.norm(combined))
        if norm > 0:
            combined /= norm
        return combined.astype(np.float32).tobytes(), embeddings, inference


class FaceEnrollmentStartView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def post(self, request):
        if request.data.get('consent') is not True:
            return Response(
                {'detail': 'Explicit informed consent is required.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        from .facenet import FACE_MODEL_VERSION

        enrollment, _ = FaceEnrollment.objects.get_or_create(
            student=request.user.student_profile
        )
        if enrollment.status == 'VERIFIED' and enrollment.model_name == FACE_MODEL_VERSION:
            return Response(
                {'detail': 'A verified face enrollment already exists.'},
                status=status.HTTP_409_CONFLICT
            )
        enrollment.consent_given = True
        enrollment.consented_at = timezone.now()
        enrollment.status = 'NOT_REGISTERED'
        enrollment.rejection_reason = ''
        enrollment.withdrawn_at = None
        enrollment.submitted_at = None
        enrollment.embedding = None
        enrollment.model_name = ''
        enrollment.model_threshold = None
        enrollment.images.all().delete()
        enrollment.save(update_fields=[
            'consent_given', 'consented_at', 'status',
            'rejection_reason', 'withdrawn_at', 'submitted_at',
            'embedding', 'model_name', 'model_threshold', 'updated_at'
        ])
        audit_log(
            request.user, 'FACE_ENROLLMENT_STARTED', target=enrollment,
            metadata={'student_id': enrollment.student.student_id}, request=request
        )
        return Response(self.serialize(enrollment), status=status.HTTP_201_CREATED)

    @staticmethod
    def serialize(enrollment):
        from .facenet import FACE_MODEL_VERSION

        return {
            'status': enrollment.status,
            'consent_given': enrollment.consent_given,
            'consented_at': enrollment.consented_at,
            'submitted_at': enrollment.submitted_at,
            'rejection_reason': enrollment.rejection_reason,
            'withdrawn_at': enrollment.withdrawn_at,
            'model_name': enrollment.model_name,
            'refresh_required': (
                enrollment.status == 'VERIFIED'
                and enrollment.model_name != FACE_MODEL_VERSION
            ),
        }


class FaceEnrollmentImageView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]
    parser_classes = [MultiPartParser, FormParser]

    def post(self, request):
        enrollment = FaceEnrollment.objects.filter(
            student=request.user.student_profile
        ).first()
        if not enrollment or not enrollment.consent_given:
            return Response(
                {'detail': 'Start the face enrollment workflow after giving consent.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        if enrollment.status == 'VERIFIED':
            return Response(
                {'detail': 'Verified enrollment cannot receive replacement images.'},
                status=status.HTTP_409_CONFLICT
            )
        if enrollment.status == 'PENDING_PROCESSING':
            return Response(
                {'detail': 'Enrollment is already processing.'},
                status=status.HTTP_409_CONFLICT
            )
        image = request.FILES.get('image')
        if not image:
            return Response(
                {'detail': 'An image file is required.',
                 'error_code': 'IMAGE_MISSING'},
                status=status.HTTP_400_BAD_REQUEST
            )
        allowed_types = {'image/jpeg', 'image/jpg', 'image/png', 'application/octet-stream'}
        if image.content_type not in allowed_types:
            return Response(
                {'detail': 'Only JPEG and PNG images are accepted.',
                 'error_code': 'INVALID_IMAGE_TYPE',
                 'received_content_type': image.content_type},
                status=status.HTTP_400_BAD_REQUEST
            )
        if image.size > 10 * 1024 * 1024:
            return Response(
                {'detail': 'Each image must be 10 MB or smaller.',
                 'error_code': 'IMAGE_TOO_LARGE'},
                status=status.HTTP_400_BAD_REQUEST
            )
        if image.size == 0:
            return Response(
                {'detail': 'The captured image is empty.',
                 'error_code': 'EMPTY_IMAGE'},
                status=status.HTTP_400_BAD_REQUEST
            )
        sequence = (request.data.get('sequence') or enrollment.images.count() + 1)
        try:
            sequence = int(sequence)
        except (TypeError, ValueError):
            sequence = enrollment.images.count() + 1
        angle = str(request.data.get('angle', 'OTHER')).upper()
        if angle not in ('FRONT', 'LEFT', 'RIGHT', 'OTHER'):
            angle = 'OTHER'

        if angle != 'OTHER':
            enrollment.images.filter(angle=angle).delete()
        elif sequence:
            enrollment.images.filter(sequence=sequence).delete()
        if enrollment.images.count() >= 5:
            return Response(
                {'detail': 'A maximum of five enrollment images is allowed.',
                 'error_code': 'IMAGE_COUNT_LIMIT'},
                status=status.HTTP_400_BAD_REQUEST
            )
        record = FaceEnrollmentImage.objects.create(
            enrollment=enrollment, image=image, sequence=sequence, angle=angle
        )
        return Response({
            'id': record.id,
            'sequence': record.sequence,
            'uploaded_at': record.uploaded_at,
        }, status=status.HTTP_201_CREATED)


class FaceEnrollmentSubmitView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def post(self, request):
        enrollment = FaceEnrollment.objects.filter(
            student=request.user.student_profile
        ).first()
        if not enrollment or not enrollment.consent_given:
            return Response(
                {'detail': 'Start the face enrollment workflow after giving consent.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        if enrollment.status == 'VERIFIED':
            return Response(
                {'detail': 'A verified enrollment already exists.'},
                status=status.HTTP_409_CONFLICT
            )
        images = list(enrollment.images.order_by('sequence')[:5])
        angles = {image.angle for image in images}
        if len(images) < 3 or not {'FRONT', 'LEFT', 'RIGHT'}.issubset(angles):
            return Response(
                {'detail': 'Submit one reviewed FRONT, LEFT and RIGHT image.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        paths = [image.image.path for image in images]
        try:
            from .facenet import FACE_MODEL_VERSION
            embedding, angle_embeddings, inference = RecognitionProvider().generate_embedding(paths)
        except Exception:
            enrollment.status = 'REJECTED'
            enrollment.rejection_reason = 'The configured recognition provider could not process the images.'
            enrollment.save(update_fields=['status', 'rejection_reason', 'updated_at'])
            return Response(
                {'detail': 'Recognition processing failed. Please resubmit after checking image quality.',
                 'status': enrollment.status},
                status=status.HTTP_422_UNPROCESSABLE_ENTITY
            )
        enrollment.embedding = embedding
        enrollment.embedding_dimensions = 512
        enrollment.model_name = FACE_MODEL_VERSION
        enrollment.model_threshold = inference.threshold
        enrollment.status = 'PENDING_VERIFICATION'
        enrollment.submitted_at = timezone.now()
        enrollment.save(update_fields=[
            'embedding', 'embedding_dimensions', 'model_name',
            'model_threshold', 'status', 'submitted_at', 'updated_at'
        ])
        for record, angle_embedding in zip(images, angle_embeddings):
            record.is_temporary = False
            record.embedding = angle_embedding.astype(np.float32).tobytes()
            record.save(update_fields=['is_temporary', 'embedding'])
        audit_log(
            request.user, 'FACE_ENROLLMENT_SUBMITTED', target=enrollment,
            metadata={'image_count': len(images)}, request=request
        )
        return Response(FaceEnrollmentStartView.serialize(enrollment))


class FaceEnrollmentStatusView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def get(self, request):
        enrollment = FaceEnrollment.objects.filter(
            student=request.user.student_profile
        ).first()
        if not enrollment:
            return Response({
                'status': 'NOT_REGISTERED',
                'consent_given': False,
                'consented_at': None,
                'submitted_at': None,
                'rejection_reason': '',
                'withdrawn_at': None,
            })
        return Response(FaceEnrollmentStartView.serialize(enrollment))


class FaceEnrollmentDeleteView(APIView):
    permission_classes = [IsAuthenticated, IsStudentRole]

    def delete(self, request):
        enrollment = FaceEnrollment.objects.filter(
            student=request.user.student_profile
        ).first()
        if not enrollment:
            return Response({'detail': 'No face enrollment exists.'}, status=status.HTTP_404_NOT_FOUND)
        enrollment.status = 'SUSPENDED'
        enrollment.embedding = None
        enrollment.withdrawn_at = timezone.now()
        enrollment.save(update_fields=['status', 'embedding', 'withdrawn_at', 'updated_at'])
        enrollment.images.all().delete()
        audit_log(
            request.user, 'FACE_ENROLLMENT_WITHDRAWN', target=enrollment,
            metadata={'student_id': enrollment.student.student_id}, request=request
        )
        return Response(FaceEnrollmentStartView.serialize(enrollment), status=status.HTTP_200_OK)


class FaceEnrollmentPendingListView(APIView):
    permission_classes = [IsAuthenticated, IsAdminOrLecturer]

    def get(self, request):
        status_filter = str(request.query_params.get('status', 'PENDING_VERIFICATION')).upper()
        allowed = {
            'PENDING_PROCESSING', 'PENDING_VERIFICATION',
            'VERIFIED', 'REJECTED', 'SUSPENDED'
        }
        if status_filter not in allowed:
            status_filter = 'PENDING_VERIFICATION'

        enrollments = (
            FaceEnrollment.objects
            .filter(status=status_filter)
            .select_related(
                'student__user',
                'student__department_record',
                'student__program',
                'reviewed_by',
            )
            .prefetch_related('images')
            .order_by('-submitted_at', '-created_at')
        )

        data = []
        for enrollment in enrollments:
            student = enrollment.student
            data.append({
                'id': enrollment.id,
                'university_id': student.user.university_id,
                'student_name': (
                    f"{student.user.first_name} {student.user.last_name}".strip()
                    or student.user.university_id
                ),
                'department': (
                    student.department_record.name
                    if student.department_record else student.department
                ),
                'program': student.program.name if student.program else None,
                'status': enrollment.status,
                'consent_given': enrollment.consent_given,
                'submitted_at': enrollment.submitted_at,
                'rejection_reason': enrollment.rejection_reason,
                'reviewed_at': enrollment.reviewed_at,
                'image_count': enrollment.images.count(),
                'angles': list(enrollment.images.values_list('angle', flat=True)),
                'model_name': enrollment.model_name,
                'embedding_dimensions': enrollment.embedding_dimensions,
            })
        return Response(data)


class FaceEnrollmentReviewView(APIView):
    permission_classes = [IsAuthenticated, IsAdminOrLecturer]

    def post(self, request, enrollment_id):
        enrollment = FaceEnrollment.objects.select_related('student').filter(
            pk=enrollment_id
        ).first()
        if not enrollment:
            return Response({'detail': 'Enrollment not found.'}, status=status.HTTP_404_NOT_FOUND)
        if enrollment.status != 'PENDING_VERIFICATION':
            return Response(
                {'detail': 'Only pending verification enrollments can be reviewed.'},
                status=status.HTTP_409_CONFLICT
            )
        decision = str(request.data.get('decision', '')).upper()
        if decision not in ('VERIFIED', 'REJECTED'):
            return Response(
                {'decision': 'Decision must be VERIFIED or REJECTED.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        enrollment.status = decision
        enrollment.rejection_reason = str(request.data.get('reason', '')).strip() if decision == 'REJECTED' else ''
        enrollment.reviewed_by = request.user
        enrollment.reviewed_at = timezone.now()
        enrollment.save(update_fields=[
            'status', 'rejection_reason', 'reviewed_by', 'reviewed_at', 'updated_at'
        ])
        StudentNotification.objects.create(
            student=enrollment.student,
            title=(
                'Face enrollment approved'
                if decision == 'VERIFIED'
                else 'Face enrollment rejected'
            ),
            description=(
                'Your face enrollment has been verified and can now be used for classroom recognition.'
                if decision == 'VERIFIED'
                else (
                    enrollment.rejection_reason
                    or 'Your face enrollment was rejected. You may review and resubmit where permitted.'
                )
            ),
            category='FACE_ENROLLMENT',
            navigation_destination='/api/v1/recognition/enrollment/status/',
            related_entity_type='FaceEnrollment',
            related_entity_id=str(enrollment.id),
        )
        audit_log(
            request.user, f'FACE_ENROLLMENT_{decision}', target=enrollment,
            metadata={'student_id': enrollment.student.student_id}, request=request
        )
        return Response({
            'id': enrollment.id,
            'status': enrollment.status,
            'rejection_reason': enrollment.rejection_reason,
            'reviewed_at': enrollment.reviewed_at,
        })


class ClassroomFaceMatchView(APIView):
    permission_classes = [IsAuthenticated, IsAdminOrLecturer]
    parser_classes = [MultiPartParser, FormParser]

    def post(self, request):
        image = request.FILES.get('image')
        if not image:
            return Response(
                {'image': 'A face image is required.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        if image.content_type not in ('image/jpeg', 'image/png'):
            return Response(
                {'image': 'Only JPEG and PNG images are accepted.'},
                status=status.HTTP_400_BAD_REQUEST
            )
        if image.size > 10 * 1024 * 1024:
            return Response(
                {'image': 'The face image must be 10 MB or smaller.'},
                status=status.HTTP_400_BAD_REQUEST
            )

        from django.core.files.storage import default_storage
        from django.core.files.base import ContentFile
        import tempfile

        try:
            from .facenet import FaceEmbeddingInference
            inference = FaceEmbeddingInference()
            with tempfile.NamedTemporaryFile(suffix='.jpg', delete=False) as temp:
                for chunk in image.chunks():
                    temp.write(chunk)
                temp_path = temp.name
            try:
                candidate = inference.embed_image(temp_path)
            finally:
                os.unlink(temp_path)
        except Exception as exc:
            return Response(
                {'detail': 'Face embedding processing failed.', 'error': str(exc)},
                status=status.HTTP_422_UNPROCESSABLE_ENTITY
            )

        threshold = inference.threshold

        matches = []
        approved = FaceEnrollment.objects.filter(status='VERIFIED').select_related('student__user')
        for enrollment in approved:
            if not enrollment.embedding:
                continue
            template = np.frombuffer(enrollment.embedding, dtype=np.float32)
            if template.shape != (512,) or not np.isfinite(template).all():
                continue
            similarity = float(candidate @ template)
            matches.append({
                'student_id': enrollment.student.student_id,
                'university_id': enrollment.student.user.university_id,
                'cosine_similarity': similarity,
                'candidate': similarity >= threshold,
            })
        matches.sort(key=lambda item: item['cosine_similarity'], reverse=True)
        return Response({
            'threshold': threshold,
            'model': 'face_model.pt',
            'embedding_dimensions': 512,
            'matches': matches[:10],
            'requires_lecturer_review': True,
        })


class LecturerRecognitionUploadView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]
    parser_classes = [MultiPartParser, FormParser]

    def post(self, request, session_id):
        lecturer = request.user.lecturer_profile
        session = AttendanceSession.objects.filter(pk=session_id, lecturer=lecturer).first()
        if not session:
            return Response({'detail': 'Attendance session not found.'}, status=404)
        if session.is_confirmed:
            return Response({'detail': 'A confirmed session cannot accept new photographs.'}, status=409)
        images = request.FILES.getlist('images')
        if not images:
            images = [request.FILES.get('image')] if request.FILES.get('image') else []
        if not images:
            return Response({'images': 'At least one classroom image is required.'}, status=400)
        if len(images) > 10:
            return Response({'images': 'A maximum of 10 images is allowed.'}, status=400)
        paths = []
        for image in images:
            if image.content_type not in ('image/jpeg', 'image/png', 'application/octet-stream'):
                return Response({'images': 'Only JPEG and PNG images are accepted.'}, status=400)
            if image.size > 10 * 1024 * 1024:
                return Response({'images': 'Each image must be 10 MB or smaller.'}, status=400)
            photo = AttendancePhoto.objects.create(session=session, image=image)
            paths.append(photo.image.path)
        requested_provider = request.data.get('provider') or request.query_params.get('provider')
        provider = get_recognition_provider(requested_provider)
        raw_boxes = request.data.get('face_boxes')
        face_boxes = None
        if raw_boxes:
            try:
                face_boxes = json.loads(raw_boxes) if isinstance(raw_boxes, str) else raw_boxes
            except (TypeError, ValueError):
                face_boxes = None

        job = RecognitionJob.objects.create(
            session=session,
            status='QUEUED',
            provider=provider.provider_name,
        )
        session.recognition_status = 'QUEUED'
        session.save(update_fields=['recognition_status'])
        try:
            payload = provider.recognize(session, paths, face_boxes=face_boxes)
            payload_status = payload.get('status', 'COMPLETED')
            job.status = 'COMPLETED'
            job.provider_job_id = payload['job_id']
            job.response_payload = payload
            job.save(update_fields=['status', 'provider_job_id', 'response_payload', 'updated_at'])
            session.recognition_status = 'COMPLETED'
            session.save(update_fields=['recognition_status'])
        except Exception as exc:
            job.status = 'FAILED'
            job.error_message = str(exc)
            job.save(update_fields=['status', 'error_message', 'updated_at'])
            session.recognition_status = 'FAILED'
            session.save(update_fields=['recognition_status'])
            return Response({'detail': 'Recognition processing failed.'}, status=422)
        audit_log(
            request.user, 'ATTENDANCE_RECOGNITION_SUBMITTED', target=session,
            metadata={'job_id': job.id, 'image_count': len(images), 'provider': provider.provider_name},
            request=request
        )
        return Response({
            'job_id': job.id,
            'provider': provider.provider_name,
            'provider_job_id': job.provider_job_id,
            'status': job.status,
            'job_status_detail': payload_status,
            'results': job.response_payload,
        }, status=202)


class LecturerRecognitionResultView(APIView):
    permission_classes = [IsAuthenticated, IsLecturerRole]

    def get(self, request, session_id):
        lecturer = request.user.lecturer_profile
        session = AttendanceSession.objects.filter(pk=session_id, lecturer=lecturer).first()
        if not session:
            return Response({'detail': 'Attendance session not found.'}, status=404)
        job = session.recognition_jobs.order_by('-created_at').first()
        if not job:
            return Response({
                'job_id': None,
                'status': 'NOT_STARTED',
                'results': [],
                'unrecognized_faces': [],
                'processing_summary': {'identified': 0, 'unidentified': 0, 'duplicates': 0},
            })
        return Response({
            'job_id': job.id,
            'provider_job_id': job.provider_job_id,
            'status': job.status,
            'results': job.response_payload,
            'error_message': job.error_message if job.status == 'FAILED' else '',
        })
