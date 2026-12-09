package com.chhavi.core.camera

enum class LensFacing { BACK, FRONT }

enum class FlashMode { OFF, ON, AUTO, TORCH }

enum class AspectRatioMode(val width: Int, val height: Int) {
    RATIO_4_3(4, 3),
    RATIO_16_9(16, 9),
    RATIO_1_1(1, 1),
}

enum class CaptureTimer { OFF, THREE_SECONDS, TEN_SECONDS }

data class CameraCapabilities(
    val isoRange: ClosedRange<Int>? = null,
    val exposureTimeRange: ClosedRange<Long>? = null,
    val focusDistanceSupported: Boolean = false,
    val minimumFocusDistance: Float = 0f,
    val exposureCompensationRange: ClosedRange<Int>? = null,
    val exposureCompensationStep: Double = 1.0,
    val whiteBalanceModes: Set<Int> = emptySet(),
    val flashAvailable: Boolean = false,
    val frontCameraAvailable: Boolean = false,
)

data class ManualCameraState(
    val iso: Int? = null,
    val exposureTimeNanos: Long? = null,
    val focusDistance: Float? = null,
    val whiteBalanceMode: Int? = null,
    val exposureCompensation: Int = 0,
)
