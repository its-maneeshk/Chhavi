# Chhavi

Chhavi is a native Android camera application designed for casual photographers and enthusiasts.

## Project Status

This workspace currently contains the completed **Phase 1 project foundation** and **Phase 2 graphics/AI foundations**:

- Multi-module Gradle structure
- Compose application entry point
- Dark-first Material 3 theme
- Camera and feature module boundaries
- Permission request flow
- Adaptive app icon resources
- Release and ProGuard configuration
- 3D LUT parser, validator, trilinear sampler, offscreen GPU processor, and CameraX SurfaceProcessor
- Four bundled 16×16×16 `.cube` LUT assets
- MediaPipe pose detector wrapper, templates, smoothing, normalization, and similarity matching
- Official MediaPipe pose model downloaded to `app/src/main/assets/models/`

CameraX lifecycle and manual controls are implemented in Phase 3. The complete camera UI and gallery implementation are implemented in Phase 4.

## Module Structure

- `:app` - application entry point, theme, navigation shell, dependency container
- `:core:camera` - CameraX and Camera2 interoperability
- `:core:gl` - LUT and GPU image processing
- `:core:pose` - MediaPipe pose detection and template matching
- `:feature:viewfinder` - Compose camera experience
- `:feature:gallery` - captured image viewer

## Next Step

Phase 4 application UI is implemented. Hardware validation remains required on a physical Android device.

## Phase 1 Verification Limitation

The Android SDK was not detected at the standard SDK location and no Gradle executable was available in the current shell. The Gradle wrapper must be able to download Gradle; open the project in Android Studio with an installed Android SDK to run:

```bash
./gradlew clean
./gradlew assembleDebug
```

## Architecture

```text
App
├── Viewfinder feature
│   ├── CameraController
│   ├── Compose controls
│   └── Pose/LUT overlays
├── Core Camera
│   ├── CameraX lifecycle
│   ├── Camera2 interop
│   └── MediaStore saving
├── Core GL
│   ├── .cube LUT parser
│   └── OpenGL ES processors
├── Core Pose
│   └── MediaPipe pose pipeline
└── Gallery feature
    └── MediaStore photograph viewer
```

## Build

```bash
./gradlew clean
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew test
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## MediaPipe Model

The official lite pose model is included at:

`app/src/main/assets/models/pose_landmarker_lite.task`

To refresh it:

```powershell
./scripts/download_pose_model.ps1
```

## Custom LUT Import

Chhavi accepts valid `.cube` LUT 3D files through Android Storage Access Framework. Invalid sizes, domains, RGB entries, and malformed files are rejected safely.

## Physical Device Validation

Camera preview, switching, flash, manual controls, pose inference, LUT preview/capture consistency, MediaStore writing, and lifecycle behavior require testing on a physical Android device.
