package com.pulsevault.app

import android.app.Application
import com.pulsevault.app.core.crash.PulseVaultCrashHandler

class PulseVaultApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PulseVaultCrashHandler.install(this, BuildConfig.VERSION_NAME)
    }
}
