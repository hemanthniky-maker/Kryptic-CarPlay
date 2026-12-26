package com.example.auto

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session

/**
 * Session owns the WebView surface controller so switching to Bookmarks or Search
 * keeps YouTube audio/video alive on the car head unit.
 */
class ParkPlayCarSession : Session() {

    private var surfaceController: ParkPlayCarSurfaceController? = null

    override fun onCreateScreen(intent: Intent): Screen {
        val controller = ParkPlayCarSurfaceController(carContext, lifecycle)
        surfaceController = controller
        return ParkPlayCarBrowserScreen(carContext, controller)
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
        surfaceController?.onConfigurationUpdated()
    }
}
