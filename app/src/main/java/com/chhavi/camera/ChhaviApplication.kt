package com.chhavi.camera

import android.app.Application

/**
 * Application entry point for Chhavi.
 *
 * Heavy camera, graphics, and pose initialization is intentionally deferred until
 * a camera owner requests it in later implementation phases.
 */
class ChhaviApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
