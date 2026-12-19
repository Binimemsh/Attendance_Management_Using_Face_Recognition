# Recognition Model Configuration

The configured provider is server-side and uses the existing Django
`RecognitionProvider` boundary.

Environment variables:
- `FACE_RECOGNITION_MODEL_PATH`: checkpoint path. Default is the development
  machine path; production must set a server-side path.
Environment:

```text
FACE_RECOGNITION_MODEL_PATH=/srv/attendance/models/face_model.pt
```

The provider imports `apps.recognition.facenet.FaceNet` directly from the
recovered notebook architecture. No architecture module environment variables
are required.

The provider must not be enabled until the architecture, input size, normalization,
embedding dimensions and threshold are validated. No similarity threshold is
invented by this integration.
