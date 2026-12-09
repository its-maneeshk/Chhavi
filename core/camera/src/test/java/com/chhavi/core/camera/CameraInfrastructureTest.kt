package com.chhavi.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraInfrastructureTest {
    @Test
    fun absentHardwareRangeIsUnavailable() {
        val capabilities = CameraCapabilities()
        assertNull(capabilities.isoRange)
        assertNull(capabilities.exposureTimeRange)
        assertFalse(capabilities.focusDistanceSupported)
        assertNull(capabilities.exposureCompensationRange)
    }

    @Test
    fun manualStatePreservesUserSelection() {
        val state = ManualCameraState(
            iso = 800,
            exposureTimeNanos = 20_000_000L,
            focusDistance = 1.5f,
            whiteBalanceMode = 1,
            exposureCompensation = 2,
        )
        assertEquals(800, state.iso)
        assertEquals(20_000_000L, state.exposureTimeNanos)
        assertEquals(1.5f, state.focusDistance!!)
        assertEquals(2, state.exposureCompensation)
    }

    @Test
    fun aspectRatiosContainValidDimensions() {
        assertEquals(4, AspectRatioMode.RATIO_4_3.width)
        assertEquals(3, AspectRatioMode.RATIO_4_3.height)
        assertEquals(16, AspectRatioMode.RATIO_16_9.width)
        assertEquals(9, AspectRatioMode.RATIO_16_9.height)
        assertEquals(1, AspectRatioMode.RATIO_1_1.width)
        assertEquals(1, AspectRatioMode.RATIO_1_1.height)
    }
}
