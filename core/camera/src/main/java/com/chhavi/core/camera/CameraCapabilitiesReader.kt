package com.chhavi.core.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CameraCapabilitiesReader {
    fun read(context: Context, cameraInfo: CameraInfo, facing: LensFacing): CameraCapabilities {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = Camera2CameraInfo.from(cameraInfo).cameraId
        val characteristics = cameraManager.getCameraCharacteristics(cameraId)

        val iso = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val exposureTime =
            characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val minFocus = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        val evRange =
            characteristics.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val evStep =
            characteristics.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
        val wbModes = characteristics
            .get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
            ?.filter {
                it == CameraMetadata.CONTROL_AWB_MODE_AUTO ||
                    it == CameraMetadata.CONTROL_AWB_MODE_OFF ||
                    it == CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT ||
                    it == CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT ||
                    it == CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT ||
                    it == CameraMetadata.CONTROL_AWB_MODE_SHADE ||
                    it == CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            }
            ?.toSet()
            ?: emptySet()
        val flashAvailable =
            characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

        var frontAvailable = facing == LensFacing.FRONT
        if (!frontAvailable) {
            frontAvailable = cameraManager.cameraIdList.any { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            }
        }

        return CameraCapabilities(
            isoRange = iso?.let { it.lower..it.upper },
            exposureTimeRange = exposureTime?.let { it.lower..it.upper },
            focusDistanceSupported = (minFocus ?: 0f) > 0f,
            minimumFocusDistance = minFocus ?: 0f,
            exposureCompensationRange = evRange?.let { it.lower..it.upper },
            exposureCompensationStep = evStep?.toDouble() ?: 1.0,
            whiteBalanceModes = wbModes,
            flashAvailable = flashAvailable,
            frontCameraAvailable = frontAvailable,
        )
    }
}
