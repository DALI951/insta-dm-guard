package com.dali951.instadmguard

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PauseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        GuardPreferencesRepository.init(context)
        val pauseUntil = GuardPreferencesRepository.currentSnapshot.pauseUntilEpochMs
        if (pauseUntil <= System.currentTimeMillis() + 1_500L) {
            GuardPreferencesRepository.setPauseUntil(context, 0L)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(PauseTimerService.NOTIFICATION_ID)
            try {
                context.stopService(Intent(context, PauseTimerService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
