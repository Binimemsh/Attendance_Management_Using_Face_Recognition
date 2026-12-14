# Android Application Architecture & Setup Guide

## 1. Project Specifications
- **Language**: Java 17 (Android Studio Gradle build). Zero Kotlin in application code.
- **Minimum SDK**: API 26 (Android 8.0 Oreo)
- **Target SDK**: API 34 (Android 14)
- **Architectural Pattern**: Modular, Clean Architecture with Repository pattern, Retrofit network communication, EncryptedSharedPreferences token management, AndroidX Biometric, Room local caching.

## 2. Dependencies
- **UI & Components**: `com.google.android.material:material:1.11.0`, `androidx.appcompat:appcompat:1.6.1`, `androidx.constraintlayout:constraintlayout:2.1.4`
- **Biometrics**: `androidx.biometric:biometric:1.2.0-alpha05`
- **Networking**: `com.squareup.retrofit2:retrofit:2.9.0`, `converter-gson`, `logging-interceptor:4.12.0`
- **Storage & Security**: `androidx.security:security-crypto:1.1.0-alpha06`, `androidx.room:room-runtime:2.6.1`
- **Camera & Hardware**: `androidx.camera:camera-core:1.3.1`, `camera-camera2`, `camera-lifecycle`, `camera-view`
- **Background Tasks**: `androidx.work:work-runtime:2.9.0`

## 3. Emulation & Networking Setup
When connecting the Android emulator to the Django backend running on localhost:
- Emulator Host Loopback: `http://10.0.2.2:8000/`
- Physical Device (LAN): `http://<DEV_MACHINE_IP>:8000/`
- `usesCleartextTraffic="true"` is enabled for local HTTP development.

## 4. Biometric Security Model
- Biometric verification strictly uses Android's Keystore-backed system prompt (`BiometricPrompt`).
- Device fingerprint and face unlock credentials never leave the Android device.
- Successful initial login with University ID and strong password is required before biometric unlock can be activated.
