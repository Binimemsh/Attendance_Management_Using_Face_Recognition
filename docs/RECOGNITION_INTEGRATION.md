# Face Recognition Integration Contract & Adapter Architecture

## 1. Adapter Architecture Overview
The face recognition engine is decoupled from the core Django application via the `RecognitionProvider` abstract base class. This ensures zero coupling to any single recognition library or external service.

```
       +---------------------------------------------+
       |   Attendance Session Business Logic         |
       +---------------------------------------------+
                              |
                              v
       +---------------------------------------------+
       |   IRecognitionProvider Interface            |
       |   - process_session_photos(session_id, ...) |
       |   - get_provider_metadata()                 |
       +---------------------------------------------+
             |                     |               |
             v                     v               v
    +-----------------+  +-----------------+  +-----------------+
    |  Mock Provider  |  |  HTTP Provider  |  |  Local Python   |
    |  (Development)  |  |  (Model Team)   |  |  Inference      |
    +-----------------+  +-----------------+  +-----------------+
```

## 2. Standard Recognition Result Output Schema
All recognition providers must return detection and recognition proposals adhering to this exact schema:

```json
{
  "job_id": "8f8b89d4-1a35-4309-8092-b43ce9b1f7a2",
  "provider": "MOCK_SIMULATOR",
  "provider_version": "1.0.0",
  "status": "COMPLETED",
  "total_faces_detected": 35,
  "processed_at": "2026-11-18T10:00:00Z",
  "detections": [
    {
      "detection_id": "det-photo1-001",
      "photo_id": "550e8400-e29b-41d4-a716-446655440000",
      "bounding_box": {
        "x": 120,
        "y": 80,
        "width": 150,
        "height": 180
      },
      "proposed_student_id": "DBU20260012",
      "match_status": "MATCHED",
      "confidence_score": 0.942,
      "diagnostics": {
        "blur_score": 0.05,
        "face_angle_yaw": -4.2
      }
    },
    {
      "detection_id": "det-photo1-002",
      "photo_id": "550e8400-e29b-41d4-a716-446655440000",
      "bounding_box": {
        "x": 350,
        "y": 95,
        "width": 140,
        "height": 170
      },
      "proposed_student_id": null,
      "match_status": "UNCERTAIN",
      "confidence_score": 0.58,
      "diagnostics": {
        "reason": "Confidence below decision threshold (0.75)"
      }
    }
  ]
}
```

## 3. Provider Specifications
1. **Mock Provider (`MockRecognitionProvider`)**:
   - Strictly for automated testing and offline development.
   - Distinctly flags results as `is_simulated: true`.
   - Generates deterministic simulated proposals based on enrolled course students.
2. **Private HTTP API Provider (`HttpApiRecognitionProvider`)**:
   - Integrates with external model team inference servers via secure HTTPS REST API.
   - Transmits classroom image multipart data and course student candidate pool.
3. **Local Python Inference Provider (`LocalPythonRecognitionProvider`)**:
   - Loads PyTorch/ONNX/FaceNet model artifacts locally when available.
   - Evaluates face detection and embeddings in-process or via background Celery worker.
