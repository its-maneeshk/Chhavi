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

Send `Continue` to start **Phase 3: Camera Infrastructure**.

## Phase 1 Verification Limitation

The Android SDK was not detected at the standard SDK location and no Gradle executable was available in the current shell. The Gradle wrapper must be able to download Gradle; open the project in Android Studio with an installed Android SDK to run:

```bash
./gradlew clean
./gradlew assembleDebug
```
