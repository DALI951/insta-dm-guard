package com.dali951.instadmguard

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class PauseTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        GuardPreferencesRepository.init(applicationContext)
        ensureNotificationChannel(applicationContext)

        val pauseUntil = GuardPreferencesRepository.currentSnapshot.pauseUntilEpochMs
        val now = System.currentTimeMillis()
        val initialRemainingSec = ((pauseUntil - now + 999L) / 1000L).coerceAtLeast(0L)

        // Always satisfy startForegroundService contract before any stopSelf() on Android 12+
        promoteToForeground(buildNotification(initialRemainingSec))

        if (intent?.action == ACTION_RESUME_NOW || pauseUntil <= now) {
            resumeNow(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        startTicker()
        return START_NOT_STICKY
    }

    private fun promoteToForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // AlarmManager still guarantees auto-resume if OS blocks foreground promotion
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            while (isActive) {
                val pauseUntil = GuardPreferencesRepository.currentSnapshot.pauseUntilEpochMs
                val now = System.currentTimeMillis()
                if (pauseUntil <= now || !GuardPreferencesRepository.currentSnapshot.masterEnabled) {
                    if (pauseUntil != 0L && pauseUntil <= now) {
                        GuardPreferencesRepository.setPauseUntil(applicationContext, 0L)
                    }
                    cancelPauseAlarm(applicationContext)
                    nm?.cancel(NOTIFICATION_ID)
                    stopSelf()
                    break
                }

                val remainingSec = ((pauseUntil - now + 999L) / 1000L).coerceAtLeast(0L)
                try {
                    nm?.notify(NOTIFICATION_ID, buildNotification(remainingSec))
                } catch (_: SecurityException) {
                }
                delay(1_000L)
            }
        }
    }

    private fun buildNotification(remainingSeconds: Long): Notification {
        val mins = remainingSeconds / 60L
        val secs = remainingSeconds % 60L
        val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)

        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resumeIntent = PendingIntent.getBroadcast(
            this,
            11,
            Intent(this, PauseAlarmReceiver::class.java).apply {
                action = ACTION_RESUME_NOW
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("InstaDM Guard Paused ($formatted)")
            .setContentText("DM-only protection resumes automatically when timer ends.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Resume Protection Now", resumeIntent)
            .build()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "insta_dm_guard_pause_timer"
        const val NOTIFICATION_ID = 4201
        const val PAUSE_DURATION_MS = 5 * 60_000L
        const val ACTION_RESUME_NOW = "com.dali951.instadmguard.ACTION_RESUME_NOW"
        private const val ALARM_REQUEST_CODE = 4202

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Temporary Guard Pause Timer",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows the live 5-minute pause countdown and Resume Now button."
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun startFiveMinutePause(context: Context) {
            val appCtx = context.applicationContext
            ensureNotificationChannel(appCtx)
            val pauseUntil = System.currentTimeMillis() + PAUSE_DURATION_MS
            GuardPreferencesRepository.setPauseUntil(appCtx, pauseUntil)
            schedulePauseAlarm(appCtx, pauseUntil)
            try {
                ContextCompat.startForegroundService(
                    appCtx,
                    Intent(appCtx, PauseTimerService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        fun resumeNow(context: Context) {
            val appCtx = context.applicationContext
            GuardPreferencesRepository.setPauseUntil(appCtx, 0L)
            cancelPauseAlarm(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            try {
                appCtx.stopService(Intent(appCtx, PauseTimerService::class.java))
            } catch (_: Exception) {
            }
        }

        private fun schedulePauseAlarm(context: Context, triggerAtEpochMs: Long) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                Intent(context, PauseAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pi)
        }

        fun cancelPauseAlarm(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                Intent(context, PauseAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
            }
        }
    }
}
