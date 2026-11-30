package com.dali951.instadmguard

import android.app.Application

class InstagramGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        GuardPreferencesRepository.init(this)
        PauseTimerService.ensureNotificationChannel(this)
    }
}
