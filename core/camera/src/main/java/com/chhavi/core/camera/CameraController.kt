package com.chhavi.core.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.view.Surface
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import com.chhavi.core.gl.LutData
import com.chhavi.core.gl.LutGpuProcessor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.delay

class CameraController(private val context: Context) {
    private val captureExecutor = Executors.newSingleThreadExecutor()
    private val saver = MediaStoreImageSaver(context)

    private val _lensFacing = MutableStateFlow(LensFacing.BACK)
    val lensFacing: StateFlow<LensFacing> = _lensFacing.asStateFlow()
    private val _flashMode = MutableStateFlow(FlashMode.OFF)
    val flashMode: StateFlow<FlashMode> = _flashMode.asStateFlow()
    private val _aspectRatio = MutableStateFlow(AspectRatioMode.RATIO_4_3)
    val aspectRatio: StateFlow<AspectRatioMode> = _aspectRatio.asStateFlow()
    private val _capabilities = MutableStateFlow(CameraCapabilities())
    val capabilities: StateFlow<CameraCapabilities> = _capabilities.asStateFlow()
    private val _manualState = MutableStateFlow(ManualCameraState())
    val manualState: StateFlow<ManualCameraState> = _manualState.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _timer = MutableStateFlow(CaptureTimer.OFF)
    val timer: StateFlow<CaptureTimer> = _timer.asStateFlow()
    private var activeLut: LutData? = null
    private var lutIntensity = 1f
    private var lutContrast = 0f
    private var lutSaturation = 0f

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var previewView: PreviewView? = null
    private var lifecycleOwner: LifecycleOwner? = null
    private var bindJob: Job? = null

    fun start(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        this.lifecycleOwner = lifecycleOwner
        this.previewView = previewView
        lifecycleOwner.lifecycleScope.launch {
            try {
                val cameraProvider = ProcessCameraProvider.awaitInstance(context)
                provider = cameraProvider
                bind()
            } catch (error: Throwable) {
                _error.value = "Unable to initialize camera: ${error.message}"
            }
        }
    }

    fun switchLens() {
        _lensFacing.value = if (_lensFacing.value == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK
        bind()
    }

    fun setFlash(mode: FlashMode) {
        _flashMode.value = mode
        val flash = camera?.cameraInfo?.hasFlashUnit() == true
        if (!flash && mode != FlashMode.OFF) {
            _error.value = "Flash is unavailable on this camera."
            _flashMode.value = FlashMode.OFF
            return
        }
        imageCapture?.flashMode = when (mode) {
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        if (mode == FlashMode.TORCH) {
            camera?.cameraControl?.enableTorch(true)
        } else {
            camera?.cameraControl?.enableTorch(false)
        }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _aspectRatio.value = mode
        bind()
    }

    fun setIso(value: Int?) {
        _manualState.value = _manualState.value.copy(iso = value)
        bind()
    }

    fun setExposureTimeNanos(value: Long?) {
        _manualState.value = _manualState.value.copy(exposureTimeNanos = value)
        bind()
    }

    fun setFocusDistance(value: Float?) {
        _manualState.value = _manualState.value.copy(focusDistance = value)
        bind()
    }

    fun setWhiteBalanceMode(value: Int?) {
        _manualState.value = _manualState.value.copy(whiteBalanceMode = value)
        bind()
    }

    fun setExposureCompensation(value: Int) {
        val state = _manualState.value.copy(exposureCompensation = value)
        _manualState.value = state
        camera?.cameraControl?.setExposureCompensationIndex(value)
    }

    fun setCaptureTimer(timer: CaptureTimer) {
        _timer.value = timer
    }

    fun setColorGrading(
        lut: LutData?,
        intensity: Float,
        contrast: Float,
        saturation: Float,
    ) {
        activeLut = lut
        lutIntensity = intensity.coerceIn(0f, 1f)
        lutContrast = contrast.coerceIn(-1f, 1f)
        lutSaturation = saturation.coerceIn(-1f, 1f)
    }

    fun capture(onResult: (Result<android.net.Uri>) -> Unit) {
        val delayMillis = when (_timer.value) {
            CaptureTimer.THREE_SECONDS -> 3000L
            CaptureTimer.TEN_SECONDS -> 10000L
            CaptureTimer.OFF -> 0L
        }
        if (delayMillis == 0L) {
            captureNow(onResult)
        } else {
            lifecycleOwner?.lifecycleScope?.launch {
                delay(delayMillis)
                withContext(Dispatchers.Main) { captureNow(onResult) }
            } ?: captureNow(onResult)
        }
    }

    private fun captureNow(onResult: (Result<android.net.Uri>) -> Unit) {
        val capture = imageCapture ?: run {
            onResult(Result.failure(IllegalStateException("Camera is not ready.")))
            return
        }
        capture.takePicture(
            captureExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: androidx.camera.core.ImageProxy) {
                    val rotation = image.imageInfo.rotationDegrees
                    val width = image.width
                    val height = image.height
                    val originalBytes = imageToJpeg(image)
                    image.close()
                    val bytes = processCapturedJpeg(originalBytes)
                    val result = saver.saveJpeg(
                        jpegBytes = bytes,
                        width = width,
                        height = height,
                        rotationDegrees = rotation,
                        aspectRatioMode = _aspectRatio.value,
                    )
                    onResult(result)
                }

                override fun onError(exception: androidx.camera.core.ImageCaptureException) {
                    onResult(Result.failure(exception))
                }
            },
        )
    }

    fun clearError() {
        _error.value = null
    }

    fun release() {
        bindJob?.cancel()
        captureExecutor.shutdown()
        provider?.unbindAll()
        provider = null
        camera = null
        preview = null
        imageCapture = null
    }

    @SuppressLint("RestrictedApi")
    private fun bind() {
        val owner = lifecycleOwner ?: return
        val provider = provider ?: return
        val view = previewView ?: return

        provider.unbindAll()
        val facing = if (_lensFacing.value == LensFacing.FRONT) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        val selector = CameraSelector.Builder().requireLensFacing(facing).build()
        val previewBuilder = Preview.Builder()
        val previewExtender = Camera2Interop.Extender(previewBuilder)
        applyCaptureRequestOptions(previewExtender)
        previewBuilder.setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
        previewBuilder.setTargetAspectRatio(
            when (_aspectRatio.value) {
                AspectRatioMode.RATIO_16_9 -> androidx.camera.core.AspectRatio.RATIO_16_9
                AspectRatioMode.RATIO_1_1 -> androidx.camera.core.AspectRatio.RATIO_4_3
                else -> androidx.camera.core.AspectRatio.RATIO_4_3
            },
        )
        preview = previewBuilder.build().also { it.setSurfaceProvider(view.surfaceProvider) }

        val captureBuilder = ImageCapture.Builder()
        val captureExtender = Camera2Interop.Extender(captureBuilder)
        applyCaptureRequestOptions(captureExtender)
        captureBuilder.setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        captureBuilder.setFlashMode(
            when (_flashMode.value) {
                FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            },
        )
        imageCapture = captureBuilder.build()

        try {
            camera = provider.bindToLifecycle(owner, selector, preview!!, imageCapture!!)
            val info = camera!!.cameraInfo
            _capabilities.value = CameraCapabilitiesReader.read(context, info, _lensFacing.value)
            applyManualControls()
        } catch (error: Throwable) {
            _error.value = "Camera unavailable: ${error.message}"
        }
    }

    private fun applyCaptureRequestOptions(extender: Camera2Interop.Extender<*>) {
        val state = _manualState.value
        extender.setCaptureRequestOption(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        state.iso?.let {
            extender.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, it)
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
        }
        state.exposureTimeNanos?.let {
            extender.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, it)
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
        }
        state.focusDistance?.let {
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            extender.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, it)
        }
        state.whiteBalanceMode?.let {
            extender.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, it)
        }
    }

    private fun applyManualControls() {
        val state = _manualState.value
        val control = camera?.cameraControl ?: return
        if (state.exposureCompensation != 0) {
            control.setExposureCompensationIndex(state.exposureCompensation)
        }
    }

    private fun imageToJpeg(image: androidx.camera.core.ImageProxy): ByteArray =
        java.nio.ByteBuffer.allocate(image.planes[0].buffer.remaining()).apply {
            image.planes[0].buffer.get(array())
        }.array()

    private fun processCapturedJpeg(bytes: ByteArray): ByteArray {
        val lut = activeLut ?: return bytes
        if (lutIntensity <= 0f) return bytes
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        LutGpuProcessor().use { processor ->
            val processed = processor.process(
                bitmap,
                lut,
                lutIntensity,
                lutContrast,
                lutSaturation,
            )
            val output = ByteArrayOutputStream()
            processed.compress(Bitmap.CompressFormat.JPEG, 96, output)
            if (processed !== bitmap) processed.recycle()
            bitmap.recycle()
            return output.toByteArray()
        }
    }
}
