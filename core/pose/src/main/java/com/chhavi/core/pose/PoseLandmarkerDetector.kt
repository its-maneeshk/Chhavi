package com.chhavi.core.pose

import android.content.Context
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.PoseLandmarkerOptions
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Asynchronous MediaPipe PoseLandmarker wrapper for live camera frames.
 */
class PoseLandmarkerDetector(
    context: Context,
    private val modelAssetPath: String = "models/pose_landmarker_lite.task",
    private val onResult: (PoseFrame?) -> Unit,
    private val onError: (Throwable) -> Unit = {},
) : AutoCloseable {
    private val executor: Executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "chhavi-pose").apply { isDaemon = true }
    }
    private val smoother = PoseSmoother()
    private val landmarker: PoseLandmarker

    init {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath(modelAssetPath)
            .build()
        val options = PoseLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumPoses(1)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinPosePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setResultListener(this::handleResult)
            .setErrorListener { error -> executor.execute { onError(error) } }
            .build()
        landmarker = PoseLandmarker.createFromOptions(context, options)
    }

    fun detect(image: MPImage, timestampMicros: Long) {
        try {
            landmarker.detectAsync(image, timestampMicros)
        } catch (error: Throwable) {
            image.close()
            executor.execute { onError(error) }
        }
    }

    private fun handleResult(result: PoseLandmarkerResult, input: MPImage) {
        try {
            val landmarks = result.landmarks().firstOrNull()?.landmarks()
                ?: run {
                    executor.execute { onResult(null) }
                    return
                }
            val points = landmarks.map { landmark ->
                PosePoint(
                    x = landmark.x(),
                    y = landmark.y(),
                    z = landmark.z(),
                    visibility = landmark.visibility().orElse(landmark.presence().orElse(1f)),
                )
            }
            val smoothed = smoother.smooth(points)
            executor.execute { onResult(PoseFrame(smoothed, result.timestampMs())) }
        } finally {
            input.close()
        }
    }

    override fun close() {
        smoother.reset()
        landmarker.close()
        if (executor is java.util.concurrent.ExecutorService) executor.shutdown()
    }
}
