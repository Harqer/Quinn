package com.musically.studio.auto

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

class LyriaCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            // Never expose the car surface to arbitrary third-party hosts in a
            // release build. Add the signed Android Auto/Automotive host
            // fingerprints to an explicit allowlist before enabling release use.
            HostValidator.Builder(applicationContext).build()
        }
    }

    override fun onCreateSession(): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return LyriaCarScreen(carContext)
            }
        }
    }
}
