package com.dbu.attendance_managment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.Image;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.dbu.attendance_managment.api.RetrofitClient;
import com.dbu.attendance_managment.auth.TokenManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.face.FaceDetection;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FaceEnrollmentActivity extends AppCompatActivity {
    private static final int CAMERA_PERMISSION_REQUEST = 7031;
    private static final int REQUIRED_CONSECUTIVE_FRAMES = 8;

    private TextView statusView;
    private TextView statusBadge;
    private CheckBox consentCheckBox;
    private PreviewView previewView;
    private TextView guidanceView;
    private TextView progressView;
    private View startButton;
    private View submitButton;
    private View reviewLayout;
    private ImageView frontImageView;
    private ImageView leftImageView;
    private ImageView rightImageView;

    private ImageCapture imageCapture;
    private FaceDetector faceDetector;
    private ExecutorService cameraExecutor;
    private ProcessCameraProvider cameraProvider;
    private final List<File> capturedFiles = new ArrayList<>();
    private final String[] angles = {"FRONT", "LEFT", "RIGHT"};
    private int captureIndex;
    private int stableFrames;
    private boolean captureInProgress;
    private boolean sequenceStarted;
    private boolean replacingCapture;
    private TokenManager tokenManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_face_enrollment);

        statusView = findViewById(R.id.tvEnrollmentStatus);
        statusBadge = findViewById(R.id.tvEnrollmentStatusBadge);
        consentCheckBox = findViewById(R.id.cbFaceConsent);
        previewView = findViewById(R.id.facePreview);
        guidanceView = findViewById(R.id.tvCaptureGuidance);
        progressView = findViewById(R.id.tvCaptureProgress);
        startButton = findViewById(R.id.btnStartFaceEnrollment);
        submitButton = findViewById(R.id.btnSubmitFaceEnrollment);
        reviewLayout = findViewById(R.id.reviewCaptureLayout);
        frontImageView = findViewById(R.id.ivFrontCapture);
        leftImageView = findViewById(R.id.ivLeftCapture);
        rightImageView = findViewById(R.id.ivRightCapture);

        MaterialToolbar toolbar = findViewById(R.id.faceToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.btnRetakeFaceEnrollment).setOnClickListener(v -> retakeEnrollment());
        findViewById(R.id.btnRetakeFront).setOnClickListener(v -> retakeAngle(0));
        findViewById(R.id.btnRetakeLeft).setOnClickListener(v -> retakeAngle(1));
        findViewById(R.id.btnRetakeRight).setOnClickListener(v -> retakeAngle(2));

        cameraExecutor = Executors.newSingleThreadExecutor();
        tokenManager = new TokenManager(this);

        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .enableTracking()
                .build();
        faceDetector = FaceDetection.getClient(options);

        startButton.setOnClickListener(v -> startEnrollment());
        submitButton.setOnClickListener(v -> submitEnrollment());
        loadStatus();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sequenceStarted = false;
        if (faceDetector != null) faceDetector.close();
        if (cameraProvider != null) cameraProvider.unbindAll();
        cameraExecutor.shutdown();
    }

    private String authorization() {
        return "Bearer " + tokenManager.getAccessToken();
    }

    private void loadStatus() {
        RetrofitClient.getApiService(this).getFaceEnrollmentStatus(authorization())
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            String status = String.valueOf(response.body().get("status"));
                            Object reason = response.body().get("rejection_reason");
                            statusView.setText("Status: " + status);
                            statusBadge.setText(status.replace('_', ' '));
                            if (reason != null && !reason.toString().isEmpty()) {
                                statusView.setText(statusView.getText() + "\nReason: " + reason);
                            }
                        } else {
                            statusView.setText("Enrollment status unavailable.");
                            statusBadge.setText("STATUS UNAVAILABLE");
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        statusView.setText("Unable to load enrollment status.");
                        statusBadge.setText("STATUS UNAVAILABLE");
                    }
                });
    }

    private void startEnrollment() {
        if (!consentCheckBox.isChecked()) {
            Toast.makeText(this, "Please give informed consent first.", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("consent", true);
        RetrofitClient.getApiService(this).startFaceEnrollment(authorization(), body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!response.isSuccessful()) {
                            Toast.makeText(FaceEnrollmentActivity.this,
                                    "Unable to start enrollment.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        resetSequence();
                        startButton.setVisibility(View.GONE);
                        consentCheckBox.setVisibility(View.GONE);
                        previewView.setVisibility(View.VISIBLE);
                        guidanceView.setVisibility(View.VISIBLE);
                        progressView.setVisibility(View.VISIBLE);
                        sequenceStarted = true;
                        requestCamera();
                        loadStatus();
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        Toast.makeText(FaceEnrollmentActivity.this,
                                "Network error: " + throwable.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void resetSequence() {
        captureIndex = 0;
        stableFrames = 0;
        captureInProgress = false;
        capturedFiles.clear();
        replacingCapture = false;
        reviewLayout.setVisibility(View.GONE);
        submitButton.setVisibility(View.GONE);
        progressView.setText("0 of 3 captured");
        updateGuidance("front");
    }

    private void requestCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            guidanceView.setText("Camera permission is required to register your face.");
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> providerFuture =
                ProcessCameraProvider.getInstance(this);
        providerFuture.addListener(() -> {
            try {
                cameraProvider = providerFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .setTargetRotation(previewView.getDisplay().getRotation())
                        .build();

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview, imageCapture, analysis);
            } catch (Exception exception) {
                guidanceView.setText("Camera unavailable: " + exception.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(@NonNull ImageProxy imageProxy) {
        if (!sequenceStarted || captureInProgress || captureIndex >= angles.length) {
            imageProxy.close();
            return;
        }

        Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }
        InputImage inputImage = InputImage.fromMediaImage(
                mediaImage, imageProxy.getImageInfo().getRotationDegrees());
        faceDetector.process(inputImage)
                .addOnSuccessListener(faces -> evaluateFaces(faces, imageProxy))
                .addOnFailureListener(error -> {
                    guidanceView.setText("Unable to detect a face. Hold still.");
                    stableFrames = 0;
                    imageProxy.close();
                });
    }

    private void evaluateFaces(List<Face> faces, ImageProxy imageProxy) {
        if (faces.size() != 1) {
            stableFrames = 0;
            guidanceView.setText(faces.isEmpty()
                    ? "Move your face into the oval."
                    : "Only one person should be visible.");
            imageProxy.close();
            return;
        }

        Face face = faces.get(0);
        android.graphics.Rect bounds = face.getBoundingBox();
        float previewWidth = previewView.getWidth();
        float previewHeight = previewView.getHeight();
        if (previewWidth <= 0 || previewHeight <= 0) {
            imageProxy.close();
            return;
        }

        float faceWidth = bounds.width();
        float faceHeight = bounds.height();
        float faceAreaRatio = (faceWidth * faceHeight) / (previewWidth * previewHeight);
        if (faceAreaRatio < 0.055f) {
            stableFrames = 0;
            guidanceView.setText("Move closer to the camera.");
            imageProxy.close();
            return;
        }
        if (faceAreaRatio > 0.42f) {
            stableFrames = 0;
            guidanceView.setText("Move slightly farther from the camera.");
            imageProxy.close();
            return;
        }

        float centerX = bounds.centerX();
        float centerY = bounds.centerY();
        boolean centered = centerX > previewWidth * 0.22f &&
                centerX < previewWidth * 0.78f &&
                centerY > previewHeight * 0.12f &&
                centerY < previewHeight * 0.88f;
        if (!centered) {
            stableFrames = 0;
            guidanceView.setText("Move your face into the oval.");
            imageProxy.close();
            return;
        }

        Float yaw = face.getHeadEulerAngleY();
        boolean angleReady;
        String instruction;
        if (captureIndex == 0) {
            angleReady = yaw >= -10f && yaw <= 10f;
            instruction = angleReady
                    ? "Hold still for the front capture."
                    : "Look directly at the camera.";
        } else if (captureIndex == 1) {
            angleReady = yaw <= -15f && yaw >= -35f;
            instruction = angleReady
                    ? "Hold still for the left capture."
                    : "Slowly turn your face to the left.";
        } else {
            angleReady = yaw >= 15f && yaw <= 35f;
            instruction = angleReady
                    ? "Hold still for the right capture."
                    : "Slowly turn your face to the right.";
        }
        guidanceView.setText(instruction);

        if (angleReady) {
            stableFrames++;
            if (stableFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                captureInProgress = true;
                stableFrames = 0;
                captureCurrentAngle();
            }
        } else {
            stableFrames = 0;
        }
        imageProxy.close();
    }

    private void updateGuidance(String angle) {
        if ("front".equals(angle)) {
            guidanceView.setText("Look directly at the camera.");
        } else if ("left".equals(angle)) {
            guidanceView.setText("Slowly turn your face to the left.");
        } else {
            guidanceView.setText("Slowly turn your face to the right.");
        }
    }

    private void captureCurrentAngle() {
        if (imageCapture == null) {
            captureInProgress = false;
            return;
        }
        File file = new File(getCacheDir(),
                "face_enrollment_" + angles[captureIndex].toLowerCase(Locale.US) + ".jpg");
        ImageCapture.OutputFileOptions options =
                new ImageCapture.OutputFileOptions.Builder(file).build();
        imageCapture.takePicture(options, cameraExecutor,
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                        runOnUiThread(() -> {
                            if (replacingCapture) {
                                while (capturedFiles.size() <= captureIndex) capturedFiles.add(new File(getCacheDir(), "placeholder.jpg"));
                                if (capturedFiles.get(captureIndex).exists()) {
                                    capturedFiles.get(captureIndex).delete();
                                }
                                capturedFiles.set(captureIndex, file);
                                replacingCapture = false;
                                sequenceStarted = false;
                                captureInProgress = false;
                                showCaptureReview();
                                return;
                            }
                            capturedFiles.add(file);
                            captureIndex++;
                            captureInProgress = false;
                            progressView.setText(captureIndex + " of 3 captured");
                            Toast.makeText(FaceEnrollmentActivity.this,
                                    angles[captureIndex - 1] + " captured", Toast.LENGTH_SHORT).show();
                            if (captureIndex >= angles.length) {
                                sequenceStarted = false;
                                showCaptureReview();
                            } else {
                                updateGuidance(captureIndex == 1 ? "left" : "right");
                            }
                        });
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        runOnUiThread(() -> {
                            captureInProgress = false;
                            guidanceView.setText("Capture failed. Hold still and try again.");
                        });
                    }
                });
    }

    private void showCaptureReview() {
        if (cameraProvider != null) cameraProvider.unbindAll();
        previewView.setVisibility(View.GONE);
        guidanceView.setVisibility(View.GONE);
        progressView.setText("3 of 3 captured");
        reviewLayout.setVisibility(View.VISIBLE);
        submitButton.setVisibility(View.VISIBLE);

        if (capturedFiles.size() == 3) {
            frontImageView.setImageBitmap(BitmapFactory.decodeFile(capturedFiles.get(0).getAbsolutePath()));
            leftImageView.setImageBitmap(BitmapFactory.decodeFile(capturedFiles.get(1).getAbsolutePath()));
            rightImageView.setImageBitmap(BitmapFactory.decodeFile(capturedFiles.get(2).getAbsolutePath()));
        }
    }

    private void retakeAngle(int index) {
        if (index < 0 || index >= 3) return;
        replacingCapture = true;
        captureIndex = index;
        stableFrames = 0;
        captureInProgress = false;
        sequenceStarted = true;
        reviewLayout.setVisibility(View.GONE);
        submitButton.setVisibility(View.GONE);
        previewView.setVisibility(View.VISIBLE);
        guidanceView.setVisibility(View.VISIBLE);
        progressView.setVisibility(View.VISIBLE);
        progressView.setText(captureIndex + " of 3 captured");
        updateGuidance(index == 0 ? "front" : index == 1 ? "left" : "right");
        startCamera();
    }

    private void retakeEnrollment() {
        for (File file : capturedFiles) {
            if (file.exists()) file.delete();
        }
        resetSequence();
        previewView.setVisibility(View.VISIBLE);
        guidanceView.setVisibility(View.VISIBLE);
        progressView.setVisibility(View.VISIBLE);
        sequenceStarted = true;
        startCamera();
    }

    private void submitEnrollment() {
        if (capturedFiles.size() != 3) {
            Toast.makeText(this, "Three images are required.", Toast.LENGTH_SHORT).show();
            return;
        }
        submitButton.setEnabled(false);
        uploadCapture(0);
    }

    private void uploadCapture(int index) {
        if (index >= capturedFiles.size()) {
            submitAfterUploads();
            return;
        }
        File file = capturedFiles.get(index);
        RequestBody angle = RequestBody.create(
                MediaType.parse("text/plain"), angles[index]);
        RequestBody sequence = RequestBody.create(
                MediaType.parse("text/plain"), String.valueOf(index + 1));
        RequestBody data = RequestBody.create(MediaType.parse("image/jpeg"), file);
        MultipartBody.Part image = MultipartBody.Part.createFormData(
                "image", file.getName(), data);

        RetrofitClient.getApiService(this)
                .uploadFaceEnrollmentImage(authorization(), image, sequence, angle)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (!response.isSuccessful()) {
                            submitButton.setEnabled(true);
                            Toast.makeText(FaceEnrollmentActivity.this,
                                    "Image upload failed: " + responseError(response),
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        uploadCapture(index + 1);
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        submitButton.setEnabled(true);
                        Toast.makeText(FaceEnrollmentActivity.this,
                                "Upload failed: " + throwable.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String responseError(Response<Map<String, Object>> response) {
        if (response.errorBody() == null) {
            return "HTTP " + response.code();
        }
        try {
            String body = response.errorBody().string();
            org.json.JSONObject json = new org.json.JSONObject(body);
            if (json.has("detail")) return json.optString("detail");
            if (json.has("image")) return json.optString("image");
            return body;
        } catch (Exception ignored) {
            return "HTTP " + response.code();
        }
    }

    private void submitAfterUploads() {
        RetrofitClient.getApiService(this).submitFaceEnrollment(authorization())
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        submitButton.setEnabled(true);
                        if (response.isSuccessful()) {
                            reviewLayout.setVisibility(View.GONE);
                            submitButton.setVisibility(View.GONE);
                            statusView.setText("Enrollment Submitted\nWaiting for verification.");
                            statusBadge.setText("PENDING VERIFICATION");
                            Toast.makeText(FaceEnrollmentActivity.this,
                                    "Enrollment submitted for verification.",
                                    Toast.LENGTH_LONG).show();
                            loadStatus();
                        } else {
                            Toast.makeText(FaceEnrollmentActivity.this,
                                    "Submission failed. Please review the images.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable throwable) {
                        submitButton.setEnabled(true);
                        Toast.makeText(FaceEnrollmentActivity.this,
                                "Network error: " + throwable.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
