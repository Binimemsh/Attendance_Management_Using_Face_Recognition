# Automatic Face Capture Pipeline

The Face Enrollment screen uses CameraX front-camera preview and ML Kit face
detection. It does not provide a manual capture button.

The sequence is FRONT, LEFT, RIGHT:
- FRONT: ML Kit yaw approximately -10° to +10°
- LEFT: approximately -35° to -15° in the current camera frame
- RIGHT: approximately 15° to 35°

ML Kit signs must be calibrated on a real device. A face is eligible only when
there is exactly one detected face, it occupies a usable preview area, it is
centered, and the required yaw remains stable for eight consecutive frames.
High-quality `ImageCapture` output is used for enrollment, not analysis frames.

After all captures, the student reviews three images and either retakes or submits.
