package com.chhavi.camera

import android.content.Context
import com.chhavi.core.camera.CameraController

/**
 * Lightweight dependency container for application-wide services.
 *
 * Concrete camera, GPU, pose, and gallery implementations will be registered here
 * as their modules are completed.
 */
class AppContainer(context: Context) {
    val applicationContext: Context = context.applicationContext
    val cameraController = CameraController(applicationContext)
}
