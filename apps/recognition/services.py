import os
from abc import ABC, abstractmethod
import numpy as np
from PIL import Image, ImageOps
from apps.academics.models import Enrollment


class RecognitionProvider(ABC):
    provider_name = 'base'

    @abstractmethod
    def recognize(self, session, image_paths, face_boxes=None):
        raise NotImplementedError


class MockRecognitionProvider(RecognitionProvider):
    """
    Deterministic simulated provider for development and UI workflow testing.
    Clearly labelled as simulated; never claims real face recognition or supplies fake confidence scores.
    """
    provider_name = 'mock'

    def recognize(self, session, image_paths, face_boxes=None):
        enrollments = list(
            Enrollment.objects.filter(course=session.course, status='ENROLLED')
            .select_related('student__user')
            .order_by('student__student_id')[:10]
        )

        results = []
        seen_student_ids = set()
        photo_count = len(image_paths)
        for idx, enrollment in enumerate(enrollments):
            student = enrollment.student
            if student.id in seen_student_ids:
                continue
            seen_student_ids.add(student.id)
            full_name = (
                f"{student.user.first_name} {student.user.last_name}".strip()
                or student.user.university_id
            )
            results.append({
                'detection_id': f'MOCK-DET-{session.id}-{idx + 1}',
                'image_index': (idx % photo_count) if photo_count else 0,
                'student_id': student.id,
                'university_id': student.user.university_id,
                'student_name': full_name,
                'match_status': 'PROPOSED_SIMULATED',
                'proposed_attendance_status': 'PRESENT',
                'confidence': None,
                'is_simulated': True,
                'provider_version': 'mock-simulated-1.0',
                'diagnostic': 'Simulated mock proposal — lecturer verification required.',
            })

        return {
            'job_id': f'REC-{session.id}',
            'status': 'COMPLETED',
            'provider': 'mock',
            'provider_version': 'mock-simulated-1.0',
            'is_simulated': True,
            'disclaimer': 'Simulated mock recognition results. Does not perform real facial recognition.',
            'results': results,
            'unrecognized_faces': [],
            'processing_summary': {
                'identified': len(results),
                'unidentified': 0,
                'duplicates': 0,
                'total_faces_detected': len(results),
                'image_count': photo_count,
            },
        }


class LocalPythonRecognitionProvider(RecognitionProvider):
    """
    Local Python inference provider using the trained FaceNet checkpoint (face_model.pt).
    Matches detected/cropped faces from classroom photos against VERIFIED FaceEnrollment
    templates of students enrolled in the session's course.
    """
    provider_name = 'local_python'
    _inference_instance = None

    @classmethod
    def _get_inference(cls):
        from .facenet import FaceEmbeddingInference
        if cls._inference_instance is None:
            cls._inference_instance = FaceEmbeddingInference()
        return cls._inference_instance

    @staticmethod
    def _crop_face(pil_img, box):
        w_img, h_img = pil_img.size
        if not isinstance(box, (list, tuple)) or len(box) < 4:
            return pil_img
        x, y, bw, bh = [float(v) for v in box[:4]]
        if bw <= 0 or bh <= 0:
            return pil_img
        pad_x = bw * 0.12
        pad_y = bh * 0.12
        left = max(0, int(round(x - pad_x)))
        top = max(0, int(round(y - pad_y)))
        right = min(w_img, int(round(x + bw + pad_x)))
        bottom = min(h_img, int(round(y + bh + pad_y)))
        if right <= left or bottom <= top:
            return pil_img
        return pil_img.crop((left, top, right, bottom))

    @staticmethod
    def _load_enrolled_templates(course):
        from .facenet import FACE_MODEL_VERSION
        from .models import FaceEnrollment

        enrolled_ids = list(
            Enrollment.objects.filter(course=course, status='ENROLLED')
            .values_list('student_id', flat=True)
            .distinct()
        )
        verified = (
            FaceEnrollment.objects
            .filter(
                student_id__in=enrolled_ids,
                status='VERIFIED',
                model_name=FACE_MODEL_VERSION,
            )
            .select_related('student__user')
            .prefetch_related('images')
        )

        templates = []
        def normalized_vector(raw):
            vec = np.frombuffer(raw, dtype=np.float32)
            if vec.shape != (512,) or not np.isfinite(vec).all():
                return None
            norm = float(np.linalg.norm(vec))
            return vec / norm if norm > 0 else None

        for fe in verified:
            vectors = []
            if fe.embedding:
                vec = normalized_vector(fe.embedding)
                if vec is not None:
                    vectors.append(vec)
            for img_rec in fe.images.all():
                if img_rec.embedding:
                    vec = normalized_vector(img_rec.embedding)
                    if vec is not None:
                        vectors.append(vec)
            if not vectors:
                continue
            student = fe.student
            full_name = (
                f"{student.user.first_name} {student.user.last_name}".strip()
                or student.user.university_id
            )
            templates.append({
                'student_id': student.id,
                'university_id': student.user.university_id,
                'student_name': full_name,
                'vectors': vectors,
            })
        return templates

    def recognize(self, session, image_paths, face_boxes=None):
        from .models import FaceEnrollment

        inference = self._get_inference()
        from .facenet import FACE_MATCH_THRESHOLD
        threshold = inference.threshold if inference.threshold is not None else FACE_MATCH_THRESHOLD
        templates = self._load_enrolled_templates(session.course)
        stale_enrollment_count = FaceEnrollment.objects.filter(
            student_id__in=Enrollment.objects.filter(
                course=session.course, status='ENROLLED'
            ).values_list('student_id', flat=True),
            status='VERIFIED',
        ).exclude(model_name=inference.model_version).count()

        face_crops = []
        crop_meta = []
        for img_idx, path in enumerate(image_paths):
            with Image.open(path) as raw_img:
                pil_img = ImageOps.exif_transpose(raw_img).convert('RGB')
                boxes_for_img = None
                if isinstance(face_boxes, dict):
                    boxes_for_img = face_boxes.get(str(img_idx))
                    if boxes_for_img is None:
                        boxes_for_img = face_boxes.get(img_idx)
                elif isinstance(face_boxes, list) and img_idx < len(face_boxes):
                    boxes_for_img = face_boxes[img_idx]

                if boxes_for_img is None:
                    # Fallback when no face boxes provided (e.g. pre-cropped photo upload)
                    face_crops.append(pil_img.copy())
                    crop_meta.append((img_idx, [0, 0, pil_img.width, pil_img.height]))
                else:
                    for box in boxes_for_img:
                        crop = self._crop_face(pil_img, box)
                        face_crops.append(crop)
                        crop_meta.append((img_idx, box))

        best_by_student = {}
        unrecognized = []
        duplicates = 0

        if face_crops and templates:
            embeddings = inference.embed_batch(face_crops)
            detections_by_image = {}
            for det_idx, (img_idx, _) in enumerate(crop_meta):
                detections_by_image.setdefault(img_idx, []).append(det_idx)

            for img_idx, detection_indices in detections_by_image.items():
                scores_by_detection = {}
                candidate_pairs = []
                for det_idx in detection_indices:
                    candidate = embeddings[det_idx]
                    scores = [
                        (max(float(candidate @ vec) for vec in tpl['vectors']), tpl_idx)
                        for tpl_idx, tpl in enumerate(templates)
                    ]
                    scores_by_detection[det_idx] = scores
                    candidate_pairs.extend(
                        (score, det_idx, tpl_idx)
                        for score, tpl_idx in scores
                        if score >= threshold
                    )

                candidate_pairs.sort(key=lambda pair: pair[0], reverse=True)
                assigned_detections = {}
                assigned_students = set()
                for score, det_idx, tpl_idx in candidate_pairs:
                    student_id = templates[tpl_idx]['student_id']
                    if det_idx in assigned_detections or student_id in assigned_students:
                        continue
                    assigned_detections[det_idx] = (score, tpl_idx)
                    assigned_students.add(student_id)

                for det_idx in detection_indices:
                    _, box = crop_meta[det_idx]
                    assignment = assigned_detections.get(det_idx)
                    if assignment:
                        best_sim, tpl_idx = assignment
                        best_match = templates[tpl_idx]
                        sid = best_match['student_id']
                        entry = {
                            'detection_id': f'LOC-DET-{session.id}-{det_idx + 1}',
                            'image_index': img_idx,
                            'bbox': box,
                            'student_id': sid,
                            'university_id': best_match['university_id'],
                            'student_name': best_match['student_name'],
                            'match_status': 'MATCHED',
                            'proposed_attendance_status': 'PRESENT',
                            'confidence': round(best_sim, 4),
                            'threshold': round(float(threshold), 4),
                            'is_simulated': False,
                            'provider_version': inference.model_version,
                            'diagnostic': f'Cosine similarity {best_sim:.3f} >= {threshold:.3f}',
                        }
                        if sid in best_by_student:
                            duplicates += 1
                            if best_sim > best_by_student[sid]['confidence']:
                                best_by_student[sid] = entry
                        else:
                            best_by_student[sid] = entry
                        continue

                    best_sim, best_tpl_idx = max(
                        scores_by_detection[det_idx], default=(-1.0, None)
                    )
                    best_match = templates[best_tpl_idx] if best_tpl_idx is not None else None
                    duplicate_candidate = best_match and best_match['student_id'] in assigned_students
                    if duplicate_candidate:
                        duplicates += 1
                    unrecognized.append({
                        'detection_id': f'LOC-UNK-{session.id}-{det_idx + 1}',
                        'image_index': img_idx,
                        'bbox': box,
                        'match_status': 'UNIDENTIFIED',
                        'best_similarity': round(best_sim, 4) if best_sim > -1.0 else None,
                        'threshold': round(float(threshold), 4),
                        'best_candidate': {
                            'student_id': best_match['student_id'],
                            'university_id': best_match['university_id'],
                            'student_name': best_match['student_name'],
                        } if best_match else None,
                        'diagnostic': (
                            'Another face in this photo was assigned to the best candidate.'
                            if duplicate_candidate else
                            'No enrolled verified student reached threshold.'
                        ),
                    })
        else:
            for det_idx, (img_idx, box) in enumerate(crop_meta):
                unrecognized.append({
                    'detection_id': f'LOC-UNK-{session.id}-{det_idx + 1}',
                    'image_index': img_idx,
                    'bbox': box,
                    'match_status': 'UNIDENTIFIED',
                    'best_similarity': None,
                    'threshold': round(float(threshold), 4),
                    'best_candidate': None,
                    'diagnostic': 'No verified enrolled face templates available for this course.',
                })

        results = sorted(
            best_by_student.values(),
            key=lambda item: item['confidence'] or 0.0,
            reverse=True,
        )
        warnings = []
        if not face_crops:
            warnings.append('No faces were detected in the uploaded classroom photo(s).')
        if stale_enrollment_count:
            warnings.append(
                f'{stale_enrollment_count} verified face enrollment(s) use older face preprocessing '
                'and were skipped. Those students must re-enroll and be verified.'
            )
        if not templates and not stale_enrollment_count:
            warnings.append(
                'No enrolled students in this course have a verified face enrollment for the current model.'
            )

        job_status = 'COMPLETED_WITH_WARNINGS' if warnings else 'COMPLETED'
        return {
            'job_id': f'LOC-{session.id}',
            'status': job_status,
            'provider': 'local_python',
            'provider_version': inference.model_version,
            'is_simulated': False,
            'threshold': round(float(threshold), 4),
            'disclaimer': ' '.join(warnings) if warnings else 'Local FaceNet model proposals — lecturer review required before confirmation.',
            'results': results,
            'unrecognized_faces': unrecognized,
            'processing_summary': {
                'identified': len(results),
                'unidentified': len(unrecognized),
                'duplicates': duplicates,
                'total_faces_detected': len(crop_meta),
                'verified_enrolled_count': len(templates),
                'stale_enrollment_count': stale_enrollment_count,
                'image_count': len(image_paths),
            },
        }


class PrivateApiRecognitionProvider(RecognitionProvider):
    provider_name = 'http'

    def recognize(self, session, image_paths, face_boxes=None):
        raise NotImplementedError('Configure PRIVATE_RECOGNITION_API_URL and provider credentials.')


def get_recognition_provider(requested_name=None):
    name = (requested_name or os.getenv('RECOGNITION_PROVIDER', 'mock')).strip().lower()
    if name in ('local', 'local_python', 'facenet'):
        return LocalPythonRecognitionProvider()
    if name in ('http', 'private_api'):
        return PrivateApiRecognitionProvider()
    return MockRecognitionProvider()
