package com.example.auto

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Entry point that registers ParkPlay in the Android Auto Customize Launcher
 * and renders the ad-shielded browser surface onto the car infotainment screen.
 */
class ParkPlayCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Allows Android Auto, Desktop Head Unit (DHU), and wireless car projection adapters
        // for personal/developer sideloaded use. For Google Play production builds, replace
        // with HostValidator.Builder allowlisting trusted hosts.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return ParkPlayCarSession()
    }
}
