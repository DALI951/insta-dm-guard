package com.dali951.instadmguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PauseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        GuardPreferencesRepository.init(context)
        if (intent?.action == PauseTimerService.ACTION_RESUME_NOW) {
            PauseTimerService.resumeNow(context)
            return
        }

        val pauseUntil = GuardPreferencesRepository.currentSnapshot.pauseUntilEpochMs
        if (pauseUntil <= System.currentTimeMillis() + 1_500L) {
            PauseTimerService.resumeNow(context)
        }
    }
}
